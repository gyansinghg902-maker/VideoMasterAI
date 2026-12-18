
package com.djgyansingh.videomasterai.auth

import android.util.Patterns
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseAuthService {

    private const val OWNER_EMAIL = "gyansinghg902@gmail.com"

    private const val DEFAULT_USER_CREDITS = 5

    private val auth: FirebaseAuth by lazy {
        FirebaseAuth.getInstance()
    }

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance()
    }

    fun currentUser(): FirebaseUser? = auth.currentUser

    fun isLoggedIn(): Boolean = auth.currentUser != null

    // Owner verification
    fun isOwner(): Boolean {
        val user = auth.currentUser ?: return false

        return user.isEmailVerified &&
            user.email?.equals(
                OWNER_EMAIL,
                ignoreCase = true
            ) == true
    }

    // Owner gets unlimited credits
    fun getEffectiveCredits(
        onResult: (Int?, String?) -> Unit
    ) {
        if (isOwner()) {
            onResult(Int.MAX_VALUE, null)
            return
        }

        getUserCredits(onResult)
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

            val owner = safeEmail.equals(
                OWNER_EMAIL,
                ignoreCase = true
            )

            val profile = hashMapOf<String, Any>(
                "uid" to user.uid,
                "name" to safeName,
                "email" to safeEmail,
                "credits" to if (owner) 0 else DEFAULT_USER_CREDITS,
                "activePlan" to if (owner) "owner" else "free",
                "createdAt" to FieldValue.serverTimestamp()
            )

            db.collection("users")
                .document(user.uid)
                .set(profile)
                .addOnSuccessListener {

                    user.sendEmailVerification()
                        .addOnCompleteListener {
                            onResult(
                                true,
                                "Account created. Email verification link bhej diya gaya hai."
                            )
                        }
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

            if (!task.isSuccessful) {
                onResult(
                    false,
                    task.exception?.localizedMessage ?: "Login failed."
                )
                return@addOnCompleteListener
            }

            val user = auth.currentUser

            if (user == null) {
                onResult(false, "User nahi mila.")
                return@addOnCompleteListener
            }

            user.reload().addOnCompleteListener {
                if (isOwner() && !user.isEmailVerified) {
                    onResult(
                        false,
                        "Owner account ke liye email verification zaroori hai."
                    )
                } else {
                    onResult(true, "Login successful.")
                }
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
                    onResult(true, "Password reset email bhej diya gaya hai.")
                } else {
                    onResult(
                        false,
                        task.exception?.localizedMessage ?: "Reset failed."
                    )
                }
            }
    }

    fun sendEmailVerification(
        onResult: (Boolean, String) -> Unit
    ) {
        val user = auth.currentUser

        if (user == null) {
            onResult(false, "User login nahi hai.")
            return
        }

        user.sendEmailVerification()
            .addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    onResult(true, "Verification email bhej diya gaya hai.")
                } else {
                    onResult(
                        false,
                        task.exception?.localizedMessage
                            ?: "Verification failed."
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
            onResult(Int.MAX_VALUE, null)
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
                    if (credits == null) "Credits data nahi mila." else null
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
