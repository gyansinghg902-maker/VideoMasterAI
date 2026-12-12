
package com.djgyansingh.videomasterai

import com.google.firebase.auth.FirebaseAuth
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

object BackendApi {

    private val client = OkHttpClient()

    private const val BASE_URL =
        "https://videomasterai.onrender.com"

    fun getCredits(
        onResult: (String) -> Unit
    ) {
        val user = FirebaseAuth.getInstance().currentUser

        if (user == null) {
            onResult("पहले Login करें")
            return
        }

        user.getIdToken(true)
            .addOnSuccessListener { result ->

                val token = result.token ?: return@addOnSuccessListener

                val request = Request.Builder()
                    .url("$BASE_URL/api/credits")
                    .addHeader(
                        "Authorization",
                        "Bearer $token"
                    )
                    .get()
                    .build()

                client.newCall(request).enqueue(
                    object : okhttp3.Callback {
                        override fun onFailure(
                            call: okhttp3.Call,
                            e: java.io.IOException
                        ) {
                            onResult(e.message ?: "Network error")
                        }

                        override fun onResponse(
                            call: okhttp3.Call,
                            response: okhttp3.Response
                        ) {
                            response.use {
                                onResult(it.body?.string() ?: "Empty response")
                            }
                        }
                    }
                )
            }
            .addOnFailureListener {
                onResult("Firebase Token Error: ${it.message}")
            }
    }
}
