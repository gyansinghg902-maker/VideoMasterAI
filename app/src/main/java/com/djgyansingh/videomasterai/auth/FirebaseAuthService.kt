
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

    fun currentUser(): FirebaseUser? {
        return auth.currentUser
    }

    fun isLoggedIn(): Boolean {
        return auth.currentUser != null
    }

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
            .addOnSuccessListener { result ->
                val user = result.user

                if (user == null) {
                    onResult(false, "Account create nahi ho paya.")
                    return@addOnSuccessListener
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
                    .addOnSuccessListener {
                        onResult(true, "Account successfully create ho gaya.")
                    }
                    .addOnFailureListener { error ->
                        onResult(
                            false,
                            error.localizedMessage ?: "User profile save nahi hua."
                        )
                    }
            }
            .addOnFailureListener { error ->
                onResult(
                    false,
                    error.localizedMessage ?: "Signup failed."
                )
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
            .addOnSuccessListener {
                onResult(true, "Login successful.")
            }
            .addOnFailureListener { error ->
                onResult(
                    false,
                    error.localizedMessage ?: "Login failed."
                )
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
            .addOnSuccessListener {
                onResult(true, "Password reset email bhej diya gaya hai.")
            }
            .addOnFailureListener { error ->
                onResult(
                    false,
                    error.localizedMessage ?: "Password reset failed."
                )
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
            .addOnSuccessListener { document ->
                val credits = document.getLong("credits")?.toInt()
                onResult(credits, null)
            }
            .addOnFailureListener { error ->
                onResult(
                    null,
                    error.localizedMessage ?: "Credits load nahi hue."
                )
            }
    }
}
