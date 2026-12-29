
package com.djgyansingh.videomasterai.ai

import android.net.Uri
import com.djgyansingh.videomasterai.billing.BillingManager
import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.AiGenerationRequest
import com.djgyansingh.videomasterai.model.AiGenerationResult
import com.djgyansingh.videomasterai.model.AiGenerationStatus
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlin.math.max

class AiVideoGeneratorEngine(
    @Suppress("unused")
    private val billingManager: BillingManager = BillingManager()
) {

    companion object {
        private const val BASE_URL =
            "https://videomasterai.onrender.com"

        private const val GENERATE_ENDPOINT =
            "$BASE_URL/api/ai/generate"

        private const val STATUS_ENDPOINT =
            "$BASE_URL/api/ai/status/"

        private const val POLL_INTERVAL_MS = 2500L
        private const val MAX_POLL_ATTEMPTS = 300
        private const val MAX_IMAGE_BYTES = 10 * 1024 * 1024

        private val ALLOWED_RATIOS =
            listOf("16:9", "9:16", "1:1", "4:5")
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(90, TimeUnit.SECONDS)
        .build()

    fun buildNormalizedRequest(
        prompt: String,
        mode: AiGenerationMode =
            AiGenerationMode.TEXT_TO_VIDEO,
        sourceImageUri: String? = null,
        aspectRatio: String = "9:16",
        durationSeconds: Int = 6,
        languageCode: String = "hi"
    ): AiGenerationRequest {

        val safeDuration = durationSeconds.coerceIn(3, 12)

        val safeRatio = aspectRatio
            .takeIf { it in ALLOWED_RATIOS }
            ?: "9:16"

        return AiGenerationRequest(
            requestId = UUID.randomUUID().toString(),
            prompt = prompt.trim().take(2000),
            mode = mode,
            sourceImageUri = sourceImageUri
                ?.takeIf { it.isNotBlank() },
            aspectRatio = safeRatio,
            durationSeconds = safeDuration,
            languageCode = languageCode.ifBlank { "hi" },
            creditCost = calculateCreditCost(
                mode,
                safeDuration
            )
        )
    }

    fun calculateCreditCost(
        mode: AiGenerationMode,
        durationSeconds: Int
    ): Int {
        val seconds = max(1, durationSeconds)

        return when (mode) {
            AiGenerationMode.TEXT_TO_VIDEO -> seconds
            AiGenerationMode.IMAGE_TO_VIDEO -> seconds * 2
        }
    }

    fun validateRequest(
        request: AiGenerationRequest
    ): String? {

        if (request.prompt.isBlank()) {
            return "Prompt cannot be empty."
        }

        if (request.prompt.length > 2000) {
            return "Prompt cannot exceed 2000 characters."
        }

        if (
            request.mode == AiGenerationMode.IMAGE_TO_VIDEO &&
            request.sourceImageUri.isNullOrBlank()
        ) {
            return "Source image is required."
        }

        if (request.durationSeconds !in 3..12) {
            return "Duration must be between 3 and 12 seconds."
        }

        if (request.aspectRatio !in ALLOWED_RATIOS) {
            return "Unsupported aspect ratio."
        }

        return null
    }

    private suspend fun firebaseToken(): String =
        withContext(Dispatchers.IO) {

            val user = FirebaseAuth.getInstance().currentUser
                ?: throw IllegalStateException(
                    "Please login before generating video."
                )

            val result = Tasks.await(user.getIdToken(false))

            result.token
                ?: throw IllegalStateException(
                    "Firebase authentication token unavailable."
                )
        }

    suspend fun generateVideo(
        request: AiGenerationRequest,
        onProgress: (Int, AiGenerationStatus) -> Unit = { _, _ -> }
    ): AiGenerationResult = withContext(Dispatchers.IO) {

        val validationError = validateRequest(request)

        if (validationError != null) {
            onProgress(0, AiGenerationStatus.FAILED)
            return@withContext failedResult(
                request,
                validationError
            )
        }

        try {
            onProgress(5, AiGenerationStatus.QUEUED)

            val token = firebaseToken()

            val predictionId = startGeneration(
                request = request,
                token = token
            )

            onProgress(15, AiGenerationStatus.PROCESSING)

            pollGeneration(
                request = request,
                predictionId = predictionId,
                token = token,
                onProgress = onProgress
            )

        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {

            onProgress(0, AiGenerationStatus.FAILED)

            failedResult(
                request,
                e.message ?: "AI generation failed."
            )
        }
    }

    private suspend fun startGeneration(
        request: AiGenerationRequest,
        token: String
    ): String = withContext(Dispatchers.IO) {

        val builder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart("prompt", request.prompt)
            .addFormDataPart(
                "mode",
                when (request.mode) {
                    AiGenerationMode.TEXT_TO_VIDEO -> "text"
                    AiGenerationMode.IMAGE_TO_VIDEO -> "image"
                }
            )
            .addFormDataPart(
                "duration",
                request.durationSeconds.toString()
            )
            .addFormDataPart(
                "aspect_ratio",
                request.aspectRatio
            )
            .addFormDataPart("resolution", "480p")

        if (request.mode == AiGenerationMode.IMAGE_TO_VIDEO) {

            val context = FirebaseApp.getInstance()
                .applicationContext

            val imageUri = Uri.parse(
                request.sourceImageUri!!
            )

            val mimeType = context.contentResolver
                .getType(imageUri)
                ?: "image/jpeg"

            if (mimeType !in listOf(
                    "image/jpeg",
                    "image/png",
                    "image/webp"
                )
            ) {
                throw IllegalArgumentException(
                    "Only JPG, PNG and WEBP images are supported."
                )
            }

            val imageBytes = context.contentResolver
                .openInputStream(imageUri)
                ?.use { input ->
                    input.readBytes()
                }
                ?: throw IllegalStateException(
                    "Unable to read selected image."
                )

            if (imageBytes.isEmpty()) {
                throw IllegalStateException(
                    "Selected image is empty."
                )
            }

            if (imageBytes.size > MAX_IMAGE_BYTES) {
                throw IllegalStateException(
                    "Image must be smaller than 10 MB."
                )
            }

            val extension = when (mimeType) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                else -> "jpg"
            }

            builder.addFormDataPart(
                "image",
                "source_image.$extension",
                imageBytes.toRequestBody(
                    mimeType.toMediaType()
                )
            )
        }

        val httpRequest = Request.Builder()
            .url(GENERATE_ENDPOINT)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .post(builder.build())
            .build()

        client.newCall(httpRequest).execute().use { response ->

            val body = response.body?.string().orEmpty()
            val json = JSONObject(body.ifBlank { "{}" })

            if (!response.isSuccessful) {
                throw IllegalStateException(
                    json.optString(
                        "error",
                        "Generation request failed: HTTP ${response.code}"
                    )
                )
            }

            if (!json.optBoolean("success", false)) {
                throw IllegalStateException(
                    json.optString(
                        "error",
                        "Generation could not start."
                    )
                )
            }

            val predictionId = json.optString("predictionId")

            if (predictionId.isBlank()) {
                throw IllegalStateException(
                    "Backend did not return prediction ID."
                )
            }

            predictionId
        }
    }

    private suspend fun pollGeneration(
        request: AiGenerationRequest,
        predictionId: String,
        token: String,
        onProgress: (Int, AiGenerationStatus) -> Unit
    ): AiGenerationResult {

        for (attempt in 0 until MAX_POLL_ATTEMPTS) {

            delay(POLL_INTERVAL_MS)

            val httpRequest = Request.Builder()
                .url(
                    STATUS_ENDPOINT + Uri.encode(predictionId)
                )
                .header("Authorization", "Bearer $token")
                .header("Accept", "application/json")
                .get()
                .build()

            val json = withContext(Dispatchers.IO) {

                client.newCall(httpRequest).execute().use { response ->

                    val body = response.body?.string().orEmpty()

                    val result = JSONObject(
                        body.ifBlank { "{}" }
                    )

                    if (!response.isSuccessful) {
                        throw IllegalStateException(
                            result.optString(
                                "error",
                                "Status request failed: HTTP ${response.code}"
                            )
                        )
                    }

                    result
                }
            }

            when (
                json.optString("status", "starting").lowercase()
            ) {

                "starting", "processing" -> {

                    val progress = (
                        20 + attempt * 60 / MAX_POLL_ATTEMPTS
                    ).coerceIn(20, 80)

                    onProgress(
                        progress,
                        AiGenerationStatus.PROCESSING
                    )
                }

                "succeeded" -> {

                    val videoUrl = json.optString("videoUrl")

                    if (
                        !videoUrl.startsWith("https://") &&
                        !videoUrl.startsWith("http://")
                    ) {
                        throw IllegalStateException(
                            "Generated video URL is missing."
                        )
                    }

                    onProgress(
                        100,
                        AiGenerationStatus.COMPLETED
                    )

                    return AiGenerationResult(
                        requestId = request.requestId,
                        status = AiGenerationStatus.COMPLETED,
                        progressPercent = 100,
                        outputUri = videoUrl,
                        creditsUsed = json.optInt(
                            "creditsCharged",
                            0
                        ),
                        errorMessage = null
                    )
                }

                "failed", "canceled" -> {

                    val error = json.optString(
                        "error",
                        "AI video generation failed."
                    )

                    onProgress(0, AiGenerationStatus.FAILED)

                    return failedResult(request, error)
                }

                else -> {
                    onProgress(
                        20,
                        AiGenerationStatus.PROCESSING
                    )
                }
            }
        }

        throw IllegalStateException(
            "Generation is taking longer than expected. Check Video History before retrying."
        )
    }

    private fun failedResult(
        request: AiGenerationRequest,
        message: String
    ): AiGenerationResult {

        return AiGenerationResult(
            requestId = request.requestId,
            status = AiGenerationStatus.FAILED,
            progressPercent = 0,
            outputUri = null,
            creditsUsed = 0,
            errorMessage = message
        )
    }
}
