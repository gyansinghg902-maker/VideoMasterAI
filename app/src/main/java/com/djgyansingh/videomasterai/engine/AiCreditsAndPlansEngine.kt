
package com.djgyansingh.videomasterai.engine

import android.content.Context
import java.util.concurrent.TimeUnit

enum class AiMode(val label: String) {
    TEXT_TO_VIDEO("Text to Video"),
    IMAGE_TO_VIDEO("Image to Video")
}

data class CreditPlan(
    val id: String,
    val priceInr: Int,
    val creditsGranted: Int?,
    val unlimitedDays: Long?,
    val title: String
)

object AiCreditPlans {

    val allPlans = listOf(
        CreditPlan("p_20", 20, 5, null, "₹20 • 5 Credits"),
        CreditPlan("p_50", 50, 15, null, "₹50 • 15 Credits"),
        CreditPlan("p_100", 100, 30, null, "₹100 • 30 Credits"),
        CreditPlan("p_150", 150, 60, null, "₹150 • 60 Credits"),
        CreditPlan("p_200", 200, null, 30L, "₹200 • Unlimited (1 Month)"),
        CreditPlan("p_999", 999, null, 365L, "₹999 • Unlimited (1 Year)")
    )

    fun findPlan(planId: String): CreditPlan? {
        return allPlans.firstOrNull { it.id == planId }
    }
}

data class AiWalletState(
    val credits: Int = 0,
    val unlimitedUntilEpochMs: Long = 0L,
    val welcomeBonusClaimed: Boolean = false
) {

    fun hasActiveUnlimited(
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        return unlimitedUntilEpochMs > nowMs
    }

    fun canGenerate(
        costPerVideo: Int = 1,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        return costPerVideo > 0 &&
            (hasActiveUnlimited(nowMs) || credits >= costPerVideo)
    }
}

class AiCreditsManager(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(
            "ai_video_gen_wallet",
            Context.MODE_PRIVATE
        )

    companion object {
        private const val KEY_CREDITS = "credits"
        private const val KEY_UNLIMITED_UNTIL = "unlimited_until"
        private const val KEY_WELCOME_CLAIMED = "welcome_claimed"
    }

    @Synchronized
    fun loadWallet(): AiWalletState {
        return AiWalletState(
            credits = prefs.getInt(KEY_CREDITS, 0).coerceAtLeast(0),
            unlimitedUntilEpochMs = prefs.getLong(
                KEY_UNLIMITED_UNTIL,
                0L
            ).coerceAtLeast(0L),
            welcomeBonusClaimed = prefs.getBoolean(
                KEY_WELCOME_CLAIMED,
                false
            )
        )
    }

    @Synchronized
    private fun saveWallet(state: AiWalletState) {
        prefs.edit()
            .putInt(KEY_CREDITS, state.credits.coerceAtLeast(0))
            .putLong(
                KEY_UNLIMITED_UNTIL,
                state.unlimitedUntilEpochMs.coerceAtLeast(0L)
            )
            .putBoolean(
                KEY_WELCOME_CLAIMED,
                state.welcomeBonusClaimed
            )
            .apply()
    }

    // पहली बार लॉगिन पर 5 Free Credits केवल एक बार।
    @Synchronized
    fun grantFirstLoginBonusIfEligible(): Pair<AiWalletState, Boolean> {
        val current = loadWallet()

        if (current.welcomeBonusClaimed) {
            return current to false
        }

        val updated = current.copy(
            credits = current.credits + 5,
            welcomeBonusClaimed = true
        )

        saveWallet(updated)

        return updated to true
    }

    // Generation शुरू करने से पहले बैलेंस जाँचें।
    @Synchronized
    fun canStartGeneration(
        costPerVideo: Int = 1
    ): Boolean {
        if (costPerVideo <= 0) return false

        return loadWallet().canGenerate(costPerVideo)
    }

    // Payment सफल और Backend से Verified होने के बाद ही इसे बुलाएँ।
    @Synchronized
    fun applySuccessfulPayment(
        plan: CreditPlan,
        paymentVerified: Boolean
    ): AiWalletState {

        val current = loadWallet()

        if (!paymentVerified) {
            return current
        }

        val now = System.currentTimeMillis()

        val updated = if (plan.unlimitedDays != null) {

            require(plan.unlimitedDays > 0)

            val baseTime = maxOf(
                now,
                current.unlimitedUntilEpochMs
            )

            current.copy(
                unlimitedUntilEpochMs = baseTime +
                    TimeUnit.DAYS.toMillis(plan.unlimitedDays)
            )

        } else {

            val creditsToAdd = plan.creditsGranted ?: 0

            require(creditsToAdd > 0)

            current.copy(
                credits = current.credits + creditsToAdd
            )
        }

        saveWallet(updated)

        return updated
    }

    // केवल सफल AI Video Generation पर Credits काटें।
    @Synchronized
    fun settleGenerationResult(
        generationSuccess: Boolean,
        costPerVideo: Int = 1
    ): AiWalletState {

        require(costPerVideo > 0)

        val current = loadWallet()

        // असफल Generation पर Credits नहीं कटेंगे।
        if (!generationSuccess) {
            return current
        }

        // Unlimited Plan में Credits नहीं कटेंगे।
        if (current.hasActiveUnlimited()) {
            return current
        }

        // पर्याप्त Credits नहीं हैं तो बैलेंस नहीं बदलेगा।
        if (current.credits < costPerVideo) {
            return current
        }

        val updated = current.copy(
            credits = current.credits - costPerVideo
        )

        saveWallet(updated)

        return updated
    }

    // Wallet की स्थिति रीफ्रेश करें।
    fun getWalletSummary(): String {
        val wallet = loadWallet()

        return if (wallet.hasActiveUnlimited()) {
            "Unlimited Active"
        } else {
            "${wallet.credits} Credits Available"
        }
    }

    // Unlimited Plan की बची हुई वैधता (दिनों में)।
    fun getRemainingPlanDays(): Long {
        val wallet = loadWallet()

        val remainingMs =
            wallet.unlimitedUntilEpochMs - System.currentTimeMillis()

        if (remainingMs <= 0L) return 0L

        return TimeUnit.MILLISECONDS.toDays(remainingMs)
    }

    // लॉगआउट पर Wallet डेटा अपने-आप Delete नहीं होगा।
    // यह ऐप के Local Wallet को साफ करने के लिए है।
    @Synchronized
    fun clearLocalWallet() {
        prefs.edit().clear().apply()
    }
}
