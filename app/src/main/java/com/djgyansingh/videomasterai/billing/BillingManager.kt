package com.djgyansingh.videomasterai.billing

import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class BillingPlanType {
    CREDIT_PACK,
    SUBSCRIPTION_MONTHLY,
    SUBSCRIPTION_YEARLY
}

data class BillingProduct(
    val id: String,
    val title: String,
    val priceInr: Int,
    val creditsGranted: Int,
    val durationDays: Int,
    val planType: BillingPlanType
)

data class BillingState(
    val isOwnerFreeAccess: Boolean = true,
    val ownerIdentifier: String = "owner_djgyansingh",
    val creditBalance: Int = 0,
    val subscriptionExpiryEpochMs: Long = 0L,
    val activePlanTitle: String? = null,
    val lastTransactionId: String? = null,
    val lastErrorMessage: String? = null
) {
    fun hasActiveSubscription(nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        return isOwnerFreeAccess || subscriptionExpiryEpochMs > nowEpochMs
    }
}

sealed interface BillingActionResult {
    data class Granted(
        val remainingCredits: Int,
        val isUnlimited: Boolean,
        val reason: String
    ) : BillingActionResult

    data class InsufficientCredits(
        val requiredCredits: Int,
        val currentCredits: Int
    ) : BillingActionResult

    data class PurchaseSuccess(
        val product: BillingProduct,
        val updatedState: BillingState
    ) : BillingActionResult

    data class Failure(
        val message: String
    ) : BillingActionResult
}

class BillingManager(
    initialState: BillingState = BillingState()
) {

    private val _state = MutableStateFlow(initialState)
    val state: StateFlow<BillingState> = _state.asStateFlow()

    fun catalogProducts(): List<BillingProduct> = listOf(
        BillingProduct(
            id = "pack_20_5cr",
            title = "5 AI & Pro Credits",
            priceInr = 20,
            creditsGranted = 5,
            durationDays = 0,
            planType = BillingPlanType.CREDIT_PACK
        ),
        BillingProduct(
            id = "pack_50_15cr",
            title = "15 AI & Pro Credits",
            priceInr = 50,
            creditsGranted = 15,
            durationDays = 0,
            planType = BillingPlanType.CREDIT_PACK
        ),
        BillingProduct(
            id = "pack_100_30cr",
            title = "30 AI & Pro Credits",
            priceInr = 100,
            creditsGranted = 30,
            durationDays = 0,
            planType = BillingPlanType.CREDIT_PACK
        ),
        BillingProduct(
            id = "pack_150_60cr",
            title = "60 AI & Pro Credits",
            priceInr = 150,
            creditsGranted = 60,
            durationDays = 0,
            planType = BillingPlanType.CREDIT_PACK
        ),
        BillingProduct(
            id = "sub_200_1m",
            title = "Unlimited – 1 महीना",
            priceInr = 200,
            creditsGranted = 0,
            durationDays = 30,
            planType = BillingPlanType.SUBSCRIPTION_MONTHLY
        ),
        BillingProduct(
            id = "sub_999_1y",
            title = "Unlimited – 1 साल",
            priceInr = 999,
            creditsGranted = 0,
            durationDays = 365,
            planType = BillingPlanType.SUBSCRIPTION_YEARLY
        )
    )

    fun setOwnerFreeAccess(enabled: Boolean, ownerId: String? = null) {
        _state.update { current ->
            current.copy(
                isOwnerFreeAccess = enabled,
                ownerIdentifier = ownerId?.takeIf { it.isNotBlank() } ?: current.ownerIdentifier,
                activePlanTitle = if (enabled) "Owner Free Unlimited" else current.activePlanTitle,
                lastErrorMessage = null
            )
        }
    }

    fun verifyOwnerAccess(
        userKeyOrId: String?,
        expectedOwnerKey: String = "owner_djgyansingh"
    ): Boolean {
        val current = _state.value
        if (current.isOwnerFreeAccess) return true
        val matches = !userKeyOrId.isNullOrBlank() &&
            (userKeyOrId == expectedOwnerKey || userKeyOrId == current.ownerIdentifier)
        if (matches) {
            setOwnerFreeAccess(enabled = true, ownerId = userKeyOrId)
        }
        return matches
    }

    fun hasUnlimitedAccess(nowEpochMs: Long = System.currentTimeMillis()): Boolean {
        val current = _state.value
        return current.isOwnerFreeAccess || current.subscriptionExpiryEpochMs > nowEpochMs
    }

    fun canPerformAction(
        creditCost: Int = 1,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        val safeCost = creditCost.coerceAtLeast(0)
        if (safeCost == 0 || hasUnlimitedAccess(nowEpochMs)) return true
        return _state.value.creditBalance >= safeCost
    }

    fun consumeCredits(
        creditCost: Int = 1,
        nowEpochMs: Long = System.currentTimeMillis()
    ): BillingActionResult {
        val safeCost = creditCost.coerceAtLeast(0)
        val current = _state.value

        if (current.isOwnerFreeAccess) {
            return BillingActionResult.Granted(
                remainingCredits = current.creditBalance,
                isUnlimited = true,
                reason = "Owner Free Access active"
            )
        }

        if (current.subscriptionExpiryEpochMs > nowEpochMs) {
            return BillingActionResult.Granted(
                remainingCredits = current.creditBalance,
                isUnlimited = true,
                reason = "Active Unlimited Subscription"
            )
        }

        if (safeCost == 0) {
            return BillingActionResult.Granted(
                remainingCredits = current.creditBalance,
                isUnlimited = false,
                reason = "Zero-cost action"
            )
        }

        if (current.creditBalance < safeCost) {
            _state.update {
                it.copy(lastErrorMessage = "Insufficient credits: required $safeCost, available ${it.creditBalance}")
            }
            return BillingActionResult.InsufficientCredits(
                requiredCredits = safeCost,
                currentCredits = current.creditBalance
            )
        }

        val updatedBalance = current.creditBalance - safeCost
        _state.update {
            it.copy(
                creditBalance = updatedBalance,
                lastErrorMessage = null
            )
        }

        return BillingActionResult.Granted(
            remainingCredits = updatedBalance,
            isUnlimited = false,
            reason = "Deducted $safeCost credits"
        )
    }

    fun applySuccessfulPurchase(
        productId: String,
        paymentReferenceId: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): BillingActionResult {
        val product = catalogProducts().find { it.id == productId }
            ?: return BillingActionResult.Failure("Unknown product ID: $productId").also { fail ->
                _state.update { it.copy(lastErrorMessage = fail.message) }
            }

        val current = _state.value
        val updatedState = when (product.planType) {
            BillingPlanType.CREDIT_PACK -> current.copy(
                creditBalance = current.creditBalance + product.creditsGranted,
                lastTransactionId = paymentReferenceId,
                lastErrorMessage = null
            )

            BillingPlanType.SUBSCRIPTION_MONTHLY,
            BillingPlanType.SUBSCRIPTION_YEARLY -> {
                val baseTime = maxOf(current.subscriptionExpiryEpochMs, nowEpochMs)
                val addedMs = TimeUnit.DAYS.toMillis(product.durationDays.toLong())
                current.copy(
                    subscriptionExpiryEpochMs = baseTime + addedMs,
                    activePlanTitle = product.title,
                    lastTransactionId = paymentReferenceId,
                    lastErrorMessage = null
                )
            }
        }

        _state.value = updatedState
        return BillingActionResult.PurchaseSuccess(
            product = product,
            updatedState = updatedState
        )
    }
}
