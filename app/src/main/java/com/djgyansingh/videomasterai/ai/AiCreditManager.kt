package com.djgyansingh.videomasterai.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

data class CreditPlan(
    val id: String,
    val title: String,
    val priceInr: Int,
    val creditsGranted: Int,
    val validityDays: Int?,
    val isUnlimited: Boolean = false
)

data class AiCreditState(
    val availableCredits: Int = 5,
    val hasClaimedWelcomeBonus: Boolean = false,
    val hasUnlimitedPass: Boolean = false,
    val unlimitedExpiryEpochMs: Long? = null,
    val totalCreditsSpent: Int = 0,
    val lastTransactionNote: String? = null
)

class AiCreditManager(
    initialState: AiCreditState = AiCreditState()
) {

    private val _creditState = MutableStateFlow(initialState)
    val creditState: StateFlow<AiCreditState> = _creditState.asStateFlow()

    val defaultPlans: List<CreditPlan> = listOf(
        CreditPlan(
            id = "starter_20",
            title = "Starter Pack (5 Credits)",
            priceInr = 20,
            creditsGranted = 5,
            validityDays = 30
        ),
        CreditPlan(
            id = "creator_99",
            title = "Creator Pack (30 Credits)",
            priceInr = 99,
            creditsGranted = 30,
            validityDays = 60
        ),
        CreditPlan(
            id = "pro_299",
            title = "Pro Pack (100 Credits)",
            priceInr = 299,
            creditsGranted = 100,
            validityDays = 90
        ),
        CreditPlan(
            id = "unlimited_999",
            title = "1-Year Unlimited Pass",
            priceInr = 999,
            creditsGranted = 0,
            validityDays = 365,
            isUnlimited = true
        )
    )

    fun grantInitialLoginBonus(bonusCredits: Int = 5): AiCreditState {
        val current = _creditState.value
        if (current.hasClaimedWelcomeBonus) return current

        val safeBonus = max(0, bonusCredits)
        val updated = current.copy(
            availableCredits = current.availableCredits + safeBonus,
            hasClaimedWelcomeBonus = true,
            lastTransactionNote = "Welcome bonus: +$safeBonus credits"
        )
        _creditState.value = updated
        return updated
    }

    fun hasActiveUnlimited(nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        val current = _creditState.value
        if (!current.hasUnlimitedPass) return false
        val expiry = current.unlimitedExpiryEpochMs ?: return true
        return nowEpochMs <= expiry
    }

    fun canAfford(
        requiredCredits: Int,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (requiredCredits <= 0) return true
        if (hasActiveUnlimited(nowEpochMs)) return true
        return _creditState.value.availableCredits >= requiredCredits
    }

    fun consumeCredits(
        amount: Int,
        reason: String = "AI Video Generation",
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        val safeAmount = max(0, amount)
        if (safeAmount == 0) return true

        val current = _creditState.value
        if (hasActiveUnlimited(nowEpochMs)) {
            _creditState.value = current.copy(
                totalCreditsSpent = current.totalCreditsSpent + safeAmount,
                lastTransactionNote = "$reason (Unlimited Pass)"
            )
            return true
        }

        if (current.availableCredits < safeAmount) {
            return false
        }

        _creditState.value = current.copy(
            availableCredits = current.availableCredits - safeAmount,
            totalCreditsSpent = current.totalCreditsSpent + safeAmount,
            lastTransactionNote = "$reason (-$safeAmount credits)"
        )
        return true
    }

    fun applyPurchasedPlan(
        plan: CreditPlan,
        purchaseTimeEpochMs: Long = System.currentTimeMillis()
    ): AiCreditState {
        val current = _creditState.value
        val updated = if (plan.isUnlimited) {
            val durationMs = (plan.validityDays ?: 365).toLong() * 24L * 60L * 60L * 1000L
            current.copy(
                hasUnlimitedPass = true,
                unlimitedExpiryEpochMs = purchaseTimeEpochMs + durationMs,
                lastTransactionNote = "Activated ${plan.title} (₹${plan.priceInr})"
            )
        } else {
            current.copy(
                availableCredits = current.availableCredits + max(0, plan.creditsGranted),
                lastTransactionNote = "Purchased ${plan.title} (+${plan.creditsGranted} credits)"
            )
        }
        _creditState.value = updated
        return updated
    }
}
