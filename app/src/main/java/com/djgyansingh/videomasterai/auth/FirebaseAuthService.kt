
package com.djgyansingh.videomasterai.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseAuthService {

    private val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun isLoggedIn(): Boolean = auth.currentUser != null

    fun signUp(
        name: String,
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (name.isBlank() || email.isBlank() || password.length < 6) {
            onResult(false, "Name, valid email aur minimum 6-character password zaroori hai.")
            return
        }

        auth.createUserWithEmailAndPassword(email.trim(), password)
            .addOnCompleteListener { task ->
                if (!task.isSuccessful) {
                    onResult(
                        false,
                        task.exception?.localizedMessage ?: "Signup failed."
                    )
                    return@addOnCompleteListener
                }

                val user = auth.currentUser

                if (user == null) {
                    onResult(false, "Account create nahi ho paya.")
                    return@addOnCompleteListener
                }

                val profile = hashMapOf<String, Any>(
                    "uid" to user.uid,
                    "name" to name.trim(),
                    "email" to email.trim(),
                    "credits" to 5,
                    "activePlan" to "free",
                    "createdAt" to FieldValue.serverTimestamp()
                )

                db.collection("users")
                    .document(user.uid)
                    .set(profile)
                    .addOnCompleteListener { saveTask ->
                        if (saveTask.isSuccessful) {
                            onResult(true, "Account successfully create ho gaya.")
                        } else {
                            onResult(
                                false,
                                saveTask.exception?.localizedMessage
                                    ?: "User profile save nahi hua."
                            )
                        }
                    }
            }
    }

    fun signIn(
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (email.isBlank() || password.isBlank()) {
            onResult(false, "Email aur password enter karein.")
            return
        }

        auth.signInWithEmailAndPassword(email.trim(), password)
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, "Login successful.")
                } else {
                    onResult(
                        false,
                        task.exception?.localizedMessage ?: "Login failed."
                    )
                }
            }
    }

    fun resetPassword(
        email: String,
        onResult: (Boolean, String) -> Unit
    ) {
        if (email.isBlank()) {
            onResult(false, "Email enter karein.")
            return
        }

        auth.sendPasswordResetEmail(email.trim())
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, "Password reset email bhej diya gaya hai.")
                } else {
                    onResult(
                        false,
                        task.exception?.localizedMessage
                            ?: "Password reset failed."
                    )
                }
            }
    }

    fun signOut() {
        auth.signOut()
    }

    fun getUserCredits(
        onResult: (Int?, String?) -> Unit
    ) {
        val user = auth.currentUser

        if (user == null) {
            onResult(null, "User login nahi hai.")
            return
        }

        db.collection("users")
            .document(user.uid)
            .get()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val credits = task.result
                        ?.getLong("credits")
                        ?.toInt()

                    onResult(credits, null)
                } else {
                    onResult(
                        null,
                        task.exception?.localizedMessage
                            ?: "Credits load nahi hue."
                    )
                }
            }
    }
}
