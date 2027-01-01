
package com.djgyansingh.videomasterai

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

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .callTimeout(180, TimeUnit.SECONDS)
        .build()

    private val mainHandler = Handler(Looper.getMainLooper())

    private val jsonType =
        "application/json; charset=utf-8".toMediaType()

    private fun deliver(
        callback: (String) -> Unit,
        message: String
    ) {
        mainHandler.post {
            callback(message)
        }
    }

    /**
     * Get Firebase ID token.
     * Used by API requests and authenticated audio playback.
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
                    if (result.token.isNullOrBlank()) {
                        onResult(
                            null,
                            "Firebase ID Token नहीं मिला"
                        )
                    } else {
                        onResult(result.token, null)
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

    private fun authenticatedRequest(
        path: String,
        method: String,
        jsonBody: String? = null,
        extraHeaders: Map<String, String> = emptyMap(),
        onResult: (String) -> Unit
    ) {
        if (!path.startsWith("/api/")) {
            deliver(onResult, "Invalid API path")
            return
        }

        getIdToken { token, tokenError ->

            if (token == null) {
                deliver(
                    onResult,
                    tokenError ?: "Authentication failed"
                )
                return@getIdToken
            }

            val url = "$BASE_URL/${path.trimStart('/')}"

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
                        )
                    ) {
                        builder.header(name, value)
                    }
                }

                val request = when (method) {
                    "POST" -> {
                        val body = (jsonBody ?: "{}")
                            .toRequestBody(jsonType)

                        builder
                            .header(
                                "Content-Type",
                                "application/json"
                            )
                            .post(body)
                            .build()
                    }

                    "GET" -> builder.get().build()

                    else -> {
                        deliver(
                            onResult,
                            "Unsupported HTTP method: $method"
                        )
                        return@getIdToken
                    }
                }

                client.newCall(request).enqueue(
                    object : Callback {

                        override fun onFailure(
                            call: Call,
                            e: IOException
                        ) {
                            deliver(
                                onResult,
                                "Network Error: ${e.message}"
                            )
                        }

                        override fun onResponse(
                            call: Call,
                            response: Response
                        ) {
                            response.use {
                                val body =
                                    it.body?.string().orEmpty()

                                val output = when {
                                    body.isNotBlank() -> body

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
                    "Request Error: ${e.message}"
                )
            }
        }
    }

    /**
     * Standard authenticated GET.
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
     * Standard authenticated JSON POST.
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
     * POST with Idempotency-Key and custom headers.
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
     * AI Song Generate.
     */
    fun generateAiSong(
        jsonBody: String,
        clientRequestId: String,
        onResult: (String) -> Unit
    ) {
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
     * Generate original lyrics.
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
     * Check AI Song provider configuration.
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
     * Refresh AI Song job status.
     */
    fun getAiSongStatus(
        jobId: String,
        onResult: (String) -> Unit
    ) {
        get(
            path = "/api/ai/song/status/${android.net.Uri.encode(jobId)}",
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
        postJson(
            path = "/api/ai/song/cancel/${android.net.Uri.encode(jobId)}",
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
