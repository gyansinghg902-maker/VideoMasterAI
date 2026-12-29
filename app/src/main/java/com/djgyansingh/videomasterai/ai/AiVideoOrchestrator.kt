
package com.djgyansingh.videomasterai.ai

import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.AiGenerationResult
import com.djgyansingh.videomasterai.model.AiGenerationStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AiOrchestratorUiState(
    val isGenerating: Boolean = false,
    val progressPercent: Int = 0,
    val status: AiGenerationStatus = AiGenerationStatus.IDLE,
    val availableCredits: Int = 5,
    val hasUnlimitedPass: Boolean = false,
    val outputUri: String? = null,
    val lastOrderId: String? = null,
    val lastPaymentId: String? = null,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class AiVideoOrchestrator(
    private val repository: AiGenerationRepository =
        AiGenerationRepository(),
    private val billingManager: AiBillingAndFirebaseManager =
        AiBillingAndFirebaseManager()
) {

    private val _uiState =
        MutableStateFlow(AiOrchestratorUiState())

    val uiState: StateFlow<AiOrchestratorUiState> =
        _uiState.asStateFlow()

    private var generationJob: Job? = null

    fun initialize(
        firebaseAppId: String? = null,
        razorpayKeyId: String? = null
    ) {
        repository.ensureWelcomeBonus()

        billingManager.initializeServices(
            firebaseAppId = firebaseAppId,
            razorpayKeyId = razorpayKeyId
        )

        syncFromState()
    }

    fun startGeneration(
        scope: CoroutineScope,
        prompt: String,
        mode: AiGenerationMode =
            AiGenerationMode.TEXT_TO_VIDEO,
        style: AiVisualStyle =
            AiVisualStyle.CINEMATIC_REALISTIC,
        sourceImageUri: String? = null,
        aspectRatio: String = "9:16",
        durationSeconds: Int = 6,
        languageCode: String = "hi"
    ) {
        if (prompt.isBlank()) {
            _uiState.value = _uiState.value.copy(
                isGenerating = false,
                status = AiGenerationStatus.FAILED,
                errorMessage = "Please enter a video prompt."
            )
            return
        }

        if (mode == AiGenerationMode.IMAGE_TO_VIDEO &&
            sourceImageUri.isNullOrBlank()
        ) {
            _uiState.value = _uiState.value.copy(
                isGenerating = false,
                status = AiGenerationStatus.FAILED,
                errorMessage = "Please select a source image."
            )
            return
        }

        generationJob?.cancel()

        repository.ensureWelcomeBonus()

        _uiState.value = _uiState.value.copy(
            isGenerating = true,
            progressPercent = 0,
            status = AiGenerationStatus.QUEUED,
            outputUri = null,
            statusMessage = "Preparing real AI video generation...",
            errorMessage = null
        )

        generationJob = scope.launch {
            try {
                val result: AiGenerationResult =
                    repository.submitGeneration(
                        rawPrompt = prompt,
                        mode = mode,
                        style = style,
                        sourceImageUri = sourceImageUri,
                        aspectRatio = aspectRatio,
                        durationSeconds = durationSeconds,
                        languageCode = languageCode
                    )

                val credits = repository.creditState.value

                val success =
                    result.status == AiGenerationStatus.COMPLETED

                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    progressPercent = result.progressPercent,
                    status = result.status,
                    availableCredits = credits.availableCredits,
                    hasUnlimitedPass = credits.hasUnlimitedPass,
                    outputUri = result.outputUri,
                    statusMessage = if (success) {
                        "AI video generated successfully. " +
                            "${result.creditsUsed} credits used."
                    } else {
                        null
                    },
                    errorMessage = if (success) {
                        null
                    } else {
                        result.errorMessage ?: "Generation failed."
                    }
                )

            } catch (e: CancellationException) {
                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    status = AiGenerationStatus.CANCELLED,
                    statusMessage = "AI generation cancelled.",
                    errorMessage = null
                )

                throw e

            } catch (e: Exception) {
                syncFromState()

                _uiState.value = _uiState.value.copy(
                    isGenerating = false,
                    status = AiGenerationStatus.FAILED,
                    outputUri = null,
                    statusMessage = null,
                    errorMessage = e.message
                        ?: "Unexpected AI generation error."
                )
            }
        }
    }

    fun initiatePlanCheckout(
        plan: CreditPlan
    ): PaymentOrderRequest {

        val order = billingManager.createRazorpayOrder(plan)

        _uiState.value = _uiState.value.copy(
            lastOrderId = order.orderId,
            statusMessage =
                "Created order ${order.orderId} for ₹${plan.priceInr}",
            errorMessage = null
        )

        return order
    }

    fun completePlanCheckout(
        order: PaymentOrderRequest,
        razorpayPaymentId: String
    ): PaymentResult {

        val paymentResult =
            billingManager.handlePaymentSuccess(
                order = order,
                razorpayPaymentId = razorpayPaymentId
            )

        if (paymentResult.success) {
            repository.applyPlanPurchase(order.plan)
        }

        syncFromState(
            lastOrderId = paymentResult.orderId,
            lastPaymentId = paymentResult.paymentId,
            statusMessage = if (paymentResult.success) {
                "Plan activated: ${order.plan.title}"
            } else {
                null
            },
            errorMessage = paymentResult.errorMessage
        )

        return paymentResult
    }

    fun failPlanCheckout(
        order: PaymentOrderRequest,
        reason: String
    ): PaymentResult {

        val failure =
            billingManager.handlePaymentFailure(
                orderId = order.orderId,
                plan = order.plan,
                errorMessage = reason
            )

        syncFromState(
            lastOrderId = failure.orderId,
            lastPaymentId = null,
            statusMessage = null,
            errorMessage = failure.errorMessage
        )

        return failure
    }

    fun cancelGeneration() {
        generationJob?.cancel()
        generationJob = null

        _uiState.value = _uiState.value.copy(
            isGenerating = false,
            status = AiGenerationStatus.CANCELLED,
            statusMessage = "AI generation cancelled.",
            errorMessage = null
        )
    }

    private fun syncFromState(
        lastOrderId: String? = _uiState.value.lastOrderId,
        lastPaymentId: String? = _uiState.value.lastPaymentId,
        statusMessage: String? = _uiState.value.statusMessage,
        errorMessage: String? = _uiState.value.errorMessage
    ) {
        val credits = repository.creditState.value

        _uiState.value = _uiState.value.copy(
            availableCredits = credits.availableCredits,
            hasUnlimitedPass = credits.hasUnlimitedPass,
            lastOrderId = lastOrderId,
            lastPaymentId = lastPaymentId,
            statusMessage = statusMessage,
            errorMessage = errorMessage
        )
    }
}
