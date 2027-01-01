
package com.djgyansingh.videomasterai.ui.screens

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

class AiUsageHistoryRepository(
    private val baseUrl: String,
    private val firebaseAuth: FirebaseAuth =
        FirebaseAuth.getInstance()
) {

    suspend fun load(): List<AiUsageHistoryItem> =
        withContext(Dispatchers.IO) {

            val user = firebaseAuth.currentUser
                ?: throw IOException(
                    "कृपया पहले लॉगिन करें।"
                )

            val token = user.getIdToken(false)
                .await()
                .token
                ?: throw IOException(
                    "Firebase login token उपलब्ध नहीं है।"
                )

            val endpoint =
                baseUrl.trimEnd('/') +
                "/api/ai/usage-history"

            val connection =
                URL(endpoint).openConnection()
                    as HttpURLConnection

            try {
                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 20000

                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $token"
                )

                connection.setRequestProperty(
                    "Accept",
                    "application/json"
                )

                val responseCode =
                    connection.responseCode

                val stream =
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val body = stream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    .orEmpty()

                if (responseCode !in 200..299) {
                    val message = runCatching {
                        org.json.JSONObject(body)
                            .optString("error")
                    }.getOrDefault(
                        "Usage history लोड नहीं हो सकी।"
                    )

                    throw IOException(
                        message.ifBlank {
                            "Usage history लोड नहीं हो सकी (HTTP $responseCode)."
                        }
                    )
                }

                val root =
                    org.json.JSONObject(body)

                val array =
                    root.optJSONArray("items")
                        ?: JSONArray()

                buildList {
                    for (index in 0 until array.length()) {
                        val item =
                            array.optJSONObject(index)
                                ?: continue

                        val status = when (
                            item.optString("status").lowercase()
                        ) {
                            "succeeded",
                            "completed" ->
                                AiUsageStatus.COMPLETED

                            "failed",
                            "canceled",
                            "cancelled" ->
                                AiUsageStatus.FAILED

                            "refunded" ->
                                AiUsageStatus.REFUNDED

                            else ->
                                AiUsageStatus.PROCESSING
                        }

                        add(
                            AiUsageHistoryItem(
                                id = item.optString("id")
                                    .ifBlank { "usage_$index" },

                                featureName = item.optString(
                                    "featureName",
                                    "AI Video Generation"
                                ),

                                description = item.optString(
                                    "description",
                                    ""
                                ),

                                creditsUsed = item.optInt(
                                    "creditsUsed",
                                    0
                                ).coerceAtLeast(0),

                                createdAt = item.optString(
                                    "createdAt",
                                    ""
                                ),

                                status = status
                            )
                        )
                    }
                }
            } finally {
                connection.disconnect()
            }
        }
}
