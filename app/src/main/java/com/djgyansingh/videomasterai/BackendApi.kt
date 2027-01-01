
package com.djgyansingh.videomasterai

import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.google.firebase.auth.FirebaseAuth
import okhttp3.Call
import okhttp3.Callback
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

object BackendApi {

    const val BASE_URL =
        "https://videomasterai.onrender.com"

    private const val JSON_CONTENT_TYPE =
        "application/json; charset=utf-8"

    private val client: OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .callTimeout(180, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .build()

    private val mainHandler =
        Handler(Looper.getMainLooper())

    private val jsonType =
        JSON_CONTENT_TYPE.toMediaType()

    private fun deliver(
        callback: (String) -> Unit,
        message: String
    ) {
        mainHandler.post {
            callback(message)
        }
    }

    /**
     * Firebase ID Token
     */
    fun getIdToken(
        forceRefresh: Boolean = false,
        onResult: (String?, String?) -> Unit
    ) {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            mainHandler.post {
                onResult(null, "पहले Login करें")
            }
            return
        }

        user.getIdToken(forceRefresh)
            .addOnSuccessListener { result ->
                mainHandler.post {
                    val token = result.token

                    if (token.isNullOrBlank()) {
                        onResult(
                            null,
                            "Firebase ID Token नहीं मिला"
                        )
                    } else {
                        onResult(token, null)
                    }
                }
            }
            .addOnFailureListener { error ->
                mainHandler.post {
                    onResult(
                        null,
                        "Firebase Token Error: ${error.message}"
                    )
                }
            }
    }

    /**
     * Common authenticated API request.
     */
    private fun authenticatedRequest(
        path: String,
        method: String,
        jsonBody: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        onResult: (String) -> Unit
    ) {
        if (!path.startsWith("/api/") ||
            path.startsWith("//") ||
            path.contains("..")
        ) {
            deliver(onResult, "Invalid API path")
            return
        }

        if (method != "GET" && method != "POST") {
            deliver(
                onResult,
                "Unsupported HTTP method: $method"
            )
            return
        }

        getIdToken { token, tokenError ->

            if (token.isNullOrBlank()) {
                deliver(
                    onResult,
                    tokenError ?: "Authentication failed"
                )
                return@getIdToken
            }

            val url = "$BASE_URL${path}"

            try {
                val builder = Request.Builder()
                    .url(url)
                    .header(
                        "Authorization",
                        "Bearer $token"
                    )
                    .header(
                        "Accept",
                        "application/json"
                    )

                extraHeaders.forEach { (name, value) ->
                    if (
                        name.isNotBlank() &&
                        value.isNotBlank() &&
                        !name.equals(
                            "Authorization",
                            ignoreCase = true
                        ) &&
                        !name.equals(
                            "Host",
                            ignoreCase = true
                        )
                    ) {
                        builder.header(name, value)
                    }
                }

                val request = when (method) {

                    "GET" -> {
                        builder.get().build()
                    }

                    "POST" -> {
                        val body = (
                            jsonBody ?: "{}"
                        ).toRequestBody(jsonType)

                        builder
                            .header(
                                "Content-Type",
                                "application/json"
                            )
                            .post(body)
                            .build()
                    }

                    else -> return@getIdToken
                }

                client.newCall(request).enqueue(
                    object : Callback {

                        override fun onFailure(
                            call: Call,
                            e: IOException
                        ) {
                            if (call.isCanceled()) {
                                deliver(
                                    onResult,
                                    "Request cancelled"
                                )
                            } else {
                                deliver(
                                    onResult,
                                    "Network Error: ${e.message ?: "Connection failed"}"
                                )
                            }
                        }

                        override fun onResponse(
                            call: Call,
                            response: Response
                        ) {
                            response.use {

                                val responseBody =
                                    it.body?.string().orEmpty()

                                val output = when {

                                    responseBody.isNotBlank() ->
                                        responseBody

                                    !it.isSuccessful ->
                                        "HTTP ${it.code}: ${it.message}"

                                    else -> "{}"
                                }

                                deliver(onResult, output)
                            }
                        }
                    }
                )

            } catch (e: Exception) {
                deliver(
                    onResult,
                    "Request Error: ${e.message ?: "Unknown error"}"
                )
            }
        }
    }

    /**
     * Authenticated GET.
     */
    fun get(
        path: String,
        onResult: (String) -> Unit
    ) {
        authenticatedRequest(
            path = path,
            method = "GET",
            onResult = onResult
        )
    }

    /**
     * GET with custom headers.
     */
    fun getWithHeaders(
        path: String,
        headers: Map<String, String>,
        onResult: (String) -> Unit
    ) {
        authenticatedRequest(
            path = path,
            method = "GET",
            extraHeaders = headers,
            onResult = onResult
        )
    }

    /**
     * Authenticated JSON POST.
     */
    fun postJson(
        path: String,
        jsonBody: String,
        onResult: (String) -> Unit
    ) {
        authenticatedRequest(
            path = path,
            method = "POST",
            jsonBody = jsonBody,
            onResult = onResult
        )
    }

    /**
     * POST with custom headers.
     */
    fun postJsonWithHeaders(
        path: String,
        jsonBody: String,
        headers: Map<String, String>,
        onResult: (String) -> Unit
    ) {
        authenticatedRequest(
            path = path,
            method = "POST",
            jsonBody = jsonBody,
            extraHeaders = headers,
            onResult = onResult
        )
    }

    /**
     * AI Song provider configuration.
     */
    fun getAiSongConfig(
        onResult: (String) -> Unit
    ) {
        get(
            path = "/api/ai/song/config",
            onResult = onResult
        )
    }

    /**
     * Generate original AI lyrics.
     */
    fun generateAiLyrics(
        jsonBody: String,
        onResult: (String) -> Unit
    ) {
        postJson(
            path = "/api/ai/song/lyrics",
            jsonBody = jsonBody,
            onResult = onResult
        )
    }

    /**
     * Generate AI Song.
     * clientRequestId is used for idempotency.
     */
    fun generateAiSong(
        jsonBody: String,
        clientRequestId: String,
        onResult: (String) -> Unit
    ) {
        if (clientRequestId.isBlank()) {
            deliver(
                onResult,
                "Invalid song request ID"
            )
            return
        }

        postJsonWithHeaders(
            path = "/api/ai/song/generate",
            jsonBody = jsonBody,
            headers = mapOf(
                "Idempotency-Key" to clientRequestId
            ),
            onResult = onResult
        )
    }

    /**
     * Get AI Song job status.
     */
    fun getAiSongStatus(
        jobId: String,
        onResult: (String) -> Unit
    ) {
        if (jobId.isBlank()) {
            deliver(onResult, "Invalid song job ID")
            return
        }

        get(
            path = "/api/ai/song/status/${Uri.encode(jobId)}",
            onResult = onResult
        )
    }

    /**
     * Cancel AI Song generation.
     */
    fun cancelAiSong(
        jobId: String,
        onResult: (String) -> Unit
    ) {
        if (jobId.isBlank()) {
            deliver(onResult, "Invalid song job ID")
            return
        }

        postJson(
            path = "/api/ai/song/cancel/${Uri.encode(jobId)}",
            jsonBody = "{}",
            onResult = onResult
        )
    }

    /**
     * Existing credits API.
     */
    fun getCredits(
        onResult: (String) -> Unit
    ) {
        get(
            path = "/api/credits",
            onResult = onResult
        )
    }
}
