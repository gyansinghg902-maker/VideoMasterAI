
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
        .build()

    private val mainHandler =
        Handler(Looper.getMainLooper())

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

    private fun authenticatedRequest(
        path: String,
        method: String,
        jsonBody: String? = null,
        onResult: (String) -> Unit
    ) {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            deliver(onResult, "पहले Login करें")
            return
        }

        user.getIdToken(true)
            .addOnSuccessListener { result ->

                val token = result.token

                if (token.isNullOrBlank()) {
                    deliver(onResult, "Firebase ID Token नहीं मिला")
                    return@addOnSuccessListener
                }

                val url = "$BASE_URL/${path.trimStart('/')}"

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

                val request = when (method) {
                    "POST" -> {
                        val body = (jsonBody ?: "{}")
                            .toRequestBody(jsonType)

                        builder
                            .post(body)
                            .build()
                    }

                    else -> builder.get().build()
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

                                val output = if (body.isNotBlank()) {
                                    body
                                } else {
                                    "HTTP ${it.code}: ${it.message}"
                                }

                                deliver(onResult, output)
                            }
                        }
                    }
                )
            }
            .addOnFailureListener { error ->
                deliver(
                    onResult,
                    "Firebase Token Error: ${error.message}"
                )
            }
    }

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

    fun getCredits(
        onResult: (String) -> Unit
    ) {
        get(
            path = "/api/credits",
            onResult = onResult
        )
    }
}
