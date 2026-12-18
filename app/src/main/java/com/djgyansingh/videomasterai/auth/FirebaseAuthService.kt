
package com.djgyansingh.videomasterai.auth

import android.util.Patterns
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseAuthService {

    private const val OWNER_UID =
        "1EJ2bv2NlShQFagvjwqKQvKLLKp1"

    private const val FREE_STARTER_CREDITS = 5
    private const val OWNER_UNLIMITED_CREDITS = Int.MAX_VALUE

    private val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun isLoggedIn(): Boolean = auth.currentUser != null

    fun isOwner(): Boolean {
        return auth.currentUser?.uid == OWNER_UID
    }

    fun getActivePlan(): String {
        return if (isOwner()) "owner_unlimited" else "free"
    }

    fun signUp(
        name: String,
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val safeName = name.trim()
        val safeEmail = email.trim()

        if (safeName.isBlank()) {
            onResult(false, "Name enter karein.")
            return
        }

        if (!Patterns.EMAIL_ADDRESS.matcher(safeEmail).matches()) {
            onResult(false, "Valid email enter karein.")
            return
        }

        if (password.length < 6) {
            onResult(false, "Password minimum 6 characters ka hona chahiye.")
            return
        }

        auth.createUserWithEmailAndPassword(
            safeEmail,
            password
        ).addOnCompleteListener { task ->

            if (!task.isSuccessful) {
                onResult(
                    false,
                    task.exception?.localizedMessage ?: "Signup failed."
                )
                return@addOnCompleteListener
            }

            val user = auth.currentUser

            if (user == null) {
                onResult(false, "Firebase user create nahi hua.")
                return@addOnCompleteListener
            }

            val owner = user.uid == OWNER_UID

            val profile = hashMapOf<String, Any>(
                "uid" to user.uid,
                "name" to safeName,
                "email" to safeEmail,
                "role" to if (owner) "owner" else "user",
                "credits" to if (owner) OWNER_UNLIMITED_CREDITS
                    else FREE_STARTER_CREDITS,
                "activePlan" to if (owner) "owner_unlimited" else "free",
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.collection("users")
                .document(user.uid)
                .set(profile)
                .addOnSuccessListener {
                    onResult(
                        true,
                        if (owner) "Owner account ready. Unlimited access."
                        else "Account successfully create ho gaya."
                    )
                }
                .addOnFailureListener { error ->
                    onResult(
                        false,
                        "Profile save error: ${error.localizedMessage}"
                    )
                }
        }
    }

    fun signIn(
        email: String,
        password: String,
        onResult: (Boolean, String) -> Unit
    ) {
        val safeEmail = email.trim()

        if (!Patterns.EMAIL_ADDRESS.matcher(safeEmail).matches() ||
            password.isBlank()
        ) {
            onResult(false, "Valid email aur password enter karein.")
            return
        }

        auth.signInWithEmailAndPassword(
            safeEmail,
            password
        ).addOnCompleteListener { task ->

            if (task.isSuccessful) {
                onResult(
                    true,
                    if (isOwner())
                        "Owner Login Successful. Unlimited Access."
                    else
                        "Login successful."
                )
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
        val safeEmail = email.trim()

        if (!Patterns.EMAIL_ADDRESS.matcher(safeEmail).matches()) {
            onResult(false, "Valid email enter karein.")
            return
        }

        auth.sendPasswordResetEmail(safeEmail)
            .addOnCompleteListener { task ->

                if (task.isSuccessful) {
                    onResult(
                        true,
                        "Password reset email bhej diya gaya hai."
                    )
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

        if (isOwner()) {
            onResult(OWNER_UNLIMITED_CREDITS, null)
            return
        }

        db.collection("users")
            .document(user.uid)
            .get()
            .addOnSuccessListener { document ->

                if (!document.exists()) {
                    onResult(null, "User profile nahi mila.")
                    return@addOnSuccessListener
                }

                val credits = document.getLong("credits")?.toInt()

                onResult(
                    credits,
                    if (credits == null)
                        "Credits data nahi mila."
                    else
                        null
                )
            }
            .addOnFailureListener { error ->
                onResult(
                    null,
                    error.localizedMessage ?: "Credits load nahi hue."
                )
            }
    }

    fun getUserIdToken(
        forceRefresh: Boolean = false,
        onResult: (String?, String?) -> Unit
    ) {
        val user = auth.currentUser

        if (user == null) {
            onResult(null, "User login nahi hai.")
            return
        }

        user.getIdToken(forceRefresh)
            .addOnSuccessListener { result ->
                onResult(result.token, null)
            }
            .addOnFailureListener { error ->
                onResult(
                    null,
                    error.localizedMessage ?: "Token fetch failed."
                )
            }
    }
}
