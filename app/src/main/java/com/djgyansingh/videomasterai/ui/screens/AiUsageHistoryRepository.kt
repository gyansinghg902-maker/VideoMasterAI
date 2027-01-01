package com.djgyansingh.videomasterai.ui.screens

import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** Reads the signed-in user's AI job history from the authenticated backend. */
class AiUsageHistoryRepository(
    private val baseUrl: String,
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    suspend fun load(): List<AiUsageHistoryItem> = withContext(Dispatchers.IO) {
        val user = firebaseAuth.currentUser
            ?: throw IOException("कृपया पहले लॉगिन करें।")
        val token = user.getIdToken(false).await().token
            ?: throw IOException("Firebase login token उपलब्ध नहीं है।")

        val endpoint = baseUrl.trimEnd('/') + "/api/ai/usage-history"
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 20000
            setRequestProperty("Authorization", "Bearer $token")
            setRequestProperty("Accept", "application/json")
        }

        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                val message = runCatching {
                    org.json.JSONObject(body).optString("error")
                }.getOrDefault("Usage history लोड नहीं हो सकी (HTTP $code).")
                throw IOException(message.ifBlank { "Usage history लोड नहीं हो सकी (HTTP $code)." })
            }

            val root = org.json.JSONObject(body)
            val array = root.optJSONArray("items") ?: JSONArray()
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val status = when (item.optString("status").lowercase()) {
                        "succeeded", "completed" -> AiUsageStatus.COMPLETED
                        "failed", "canceled", "cancelled" -> AiUsageStatus.FAILED
                        "refunded" -> AiUsageStatus.REFUNDED
                        else -> AiUsageStatus.PROCESSING
                    }
                    add(
                        AiUsageHistoryItem(
                            id = item.optString("id"),
                            featureName = item.optString("featureName", "AI Video Generation"),
                            description = item.optString("description", ""),
                            creditsUsed = item.optInt("creditsUsed", 0).coerceAtLeast(0),
                            createdAt = item.optString("createdAt", ""),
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
