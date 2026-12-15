package com.djgyansingh.videomasterai.ai

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

data class PaymentOrderRequest(
    val orderId: String,
    val plan: CreditPlan,
    val currency: String = "INR",
    val amountPaise: Int,
    val userId: String? = null
)

data class PaymentResult(
    val success: Boolean,
    val orderId: String,
    val paymentId: String? = null,
    val plan: CreditPlan? = null,
    val errorMessage: String? = null
)

data class CloudSessionState(
    val isFirebaseReady: Boolean = false,
    val isRazorpayConfigured: Boolean = false,
    val currentUserId: String? = null,
    val isAnonymousUser: Boolean = true,
    val lastOrderId: String? = null,
    val lastError: String? = null
)

class AiBillingAndFirebaseManager(
    private val creditManager: AiCreditManager = AiCreditManager()
) {

    private val _sessionState = MutableStateFlow(CloudSessionState())
    val sessionState: StateFlow<CloudSessionState> = _sessionState.asStateFlow()

    fun initializeServices(
        firebaseAppId: String? = null,
        razorpayKeyId: String? = null
    ): CloudSessionState {
        val firebaseOk = !firebaseAppId.isNullOrBlank()
        val razorpayOk = !razorpayKeyId.isNullOrBlank()
        val userId = _sessionState.value.currentUserId ?: "guest_${UUID.randomUUID().toString().take(8)}"

        val updated = _sessionState.value.copy(
            isFirebaseReady = firebaseOk,
            isRazorpayConfigured = razorpayOk,
            currentUserId = userId,
            isAnonymousUser = true,
            lastError = null
        )
        _sessionState.value = updated
        return updated
    }

    fun signInUser(userId: String, isAnonymous: Boolean = false): CloudSessionState {
        val cleanId = userId.trim().ifBlank { "guest_${UUID.randomUUID().toString().take(8)}" }
        val updated = _sessionState.value.copy(
            currentUserId = cleanId,
            isAnonymousUser = isAnonymous,
            lastError = null
        )
        _sessionState.value = updated
        return updated
    }

    fun createRazorpayOrder(plan: CreditPlan): PaymentOrderRequest {
        val orderId = "order_${UUID.randomUUID().toString().replace("-", "").take(14)}"
        val amountPaise = plan.priceInr.coerceAtLeast(1) * 100
        _sessionState.value = _sessionState.value.copy(
            lastOrderId = orderId,
            lastError = null
        )
        return PaymentOrderRequest(
            orderId = orderId,
            plan = plan,
            currency = "INR",
            amountPaise = amountPaise,
            userId = _sessionState.value.currentUserId
        )
    }

    fun handlePaymentSuccess(
        order: PaymentOrderRequest,
        razorpayPaymentId: String = "pay_${UUID.randomUUID().toString().replace("-", "").take(14)}",
        purchaseTimeEpochMs: Long = System.currentTimeMillis()
    ): PaymentResult {
        if (razorpayPaymentId.isBlank()) {
            val err = "Invalid payment ID"
            _sessionState.value = _sessionState.value.copy(lastError = err)
            return PaymentResult(
                success = false,
                orderId = order.orderId,
                plan = order.plan,
                errorMessage = err
            )
        }

        creditManager.applyPurchasedPlan(
            plan = order.plan,
            purchaseTimeEpochMs = purchaseTimeEpochMs
        )

        _sessionState.value = _sessionState.value.copy(
            lastOrderId = order.orderId,
            lastError = null
        )

        return PaymentResult(
            success = true,
            orderId = order.orderId,
            paymentId = razorpayPaymentId,
            plan = order.plan,
            errorMessage = null
        )
    }

    fun handlePaymentFailure(
        orderId: String,
        plan: CreditPlan? = null,
        errorMessage: String = "Payment cancelled or failed"
    ): PaymentResult {
        val cleanErr = errorMessage.ifBlank { "Payment cancelled or failed" }
        _sessionState.value = _sessionState.value.copy(
            lastOrderId = orderId,
            lastError = cleanErr
        )
        return PaymentResult(
            success = false,
            orderId = orderId,
            plan = plan,
            errorMessage = cleanErr
        )
    }
}
