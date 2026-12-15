package com.djgyansingh.videomasterai.ai

import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.AiGenerationRequest
import com.djgyansingh.videomasterai.model.AiGenerationResult
import com.djgyansingh.videomasterai.model.AiGenerationStatus
import kotlinx.coroutines.delay
import java.util.UUID
import kotlin.math.max

class AiVideoGeneratorEngine {

    fun buildNormalizedRequest(
        prompt: String,
        mode: AiGenerationMode = AiGenerationMode.TEXT_TO_VIDEO,
        sourceImageUri: String? = null,
        aspectRatio: String = "9:16",
        durationSeconds: Int = 6,
        languageCode: String = "hi"
    ): AiGenerationRequest {
        val cleanedPrompt = prompt.trim()
        val safeDuration = durationSeconds.coerceIn(3, 15)
        val safeRatio = aspectRatio.ifBlank { "9:16" }
        val safeLang = languageCode.ifBlank { "hi" }
        val creditCost = calculateCreditCost(mode = mode, durationSeconds = safeDuration)

        return AiGenerationRequest(
            requestId = UUID.randomUUID().toString(),
            prompt = cleanedPrompt,
            mode = mode,
            sourceImageUri = sourceImageUri?.takeIf { it.isNotBlank() },
            aspectRatio = safeRatio,
            durationSeconds = safeDuration,
            languageCode = safeLang,
            creditCost = creditCost
        )
    }

    fun calculateCreditCost(
        mode: AiGenerationMode,
        durationSeconds: Int
    ): Int {
        val safeDuration = max(1, durationSeconds)
        val basePerSecond = when (mode) {
            AiGenerationMode.TEXT_TO_VIDEO -> 1
            AiGenerationMode.IMAGE_TO_VIDEO -> 2
        }
        return max(1, safeDuration * basePerSecond)
    }

    fun validateRequest(request: AiGenerationRequest): String? {
        if (request.prompt.isBlank()) {
            return "Prompt cannot be empty"
        }
        if (request.mode == AiGenerationMode.IMAGE_TO_VIDEO && request.sourceImageUri.isNullOrBlank()) {
            return "Source image is required for Image-to-Video mode"
        }
        if (request.durationSeconds <= 0) {
            return "Duration must be greater than zero"
        }
        return null
    }

    suspend fun generateVideo(
        request: AiGenerationRequest,
        onProgress: (Int, AiGenerationStatus) -> Unit = { _, _ -> }
    ): AiGenerationResult {
        val validationError = validateRequest(request)
        if (validationError != null) {
            onProgress(0, AiGenerationStatus.FAILED)
            return AiGenerationResult(
                requestId = request.requestId,
                status = AiGenerationStatus.FAILED,
                progressPercent = 0,
                outputUri = null,
                creditsUsed = 0,
                errorMessage = validationError
            )
        }

        onProgress(10, AiGenerationStatus.QUEUED)
        delay(120L)

        onProgress(40, AiGenerationStatus.PROCESSING)
        delay(180L)

        onProgress(80, AiGenerationStatus.RENDERING)
        delay(180L)

        val generatedUri = "file:///android_asset/ai_generated_${request.requestId}.mp4"
        onProgress(100, AiGenerationStatus.COMPLETED)

        return AiGenerationResult(
            requestId = request.requestId,
            status = AiGenerationStatus.COMPLETED,
            progressPercent = 100,
            outputUri = generatedUri,
            creditsUsed = request.creditCost,
            errorMessage = null
        )
    }
}
