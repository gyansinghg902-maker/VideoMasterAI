package com.djgyansingh.videomasterai.ai

import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.AiGenerationRequest
import com.djgyansingh.videomasterai.model.AiGenerationResult
import com.djgyansingh.videomasterai.model.AiGenerationStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class AiGenerationHistoryEntry(
    val request: AiGenerationRequest,
    val result: AiGenerationResult,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

class AiGenerationRepository(
    private val generatorEngine: AiVideoGeneratorEngine = AiVideoGeneratorEngine(),
    private val promptBuilder: AiPromptBuilder = AiPromptBuilder(),
    private val creditManager: AiCreditManager = AiCreditManager()
) {

    private val _history = MutableStateFlow<List<AiGenerationHistoryEntry>>(emptyList())
    val history: StateFlow<List<AiGenerationHistoryEntry>> = _history.asStateFlow()

    private val _activeResult = MutableStateFlow<AiGenerationResult?>(null)
    val activeResult: StateFlow<AiGenerationResult?> = _activeResult.asStateFlow()

    val creditState: StateFlow<AiCreditState> = creditManager.creditState

    fun ensureWelcomeBonus() {
        creditManager.grantInitialLoginBonus(bonusCredits = 5)
    }

    suspend fun submitGeneration(
        rawPrompt: String,
        mode: AiGenerationMode = AiGenerationMode.TEXT_TO_VIDEO,
        style: AiVisualStyle = AiVisualStyle.CINEMATIC_REALISTIC,
        sourceImageUri: String? = null,
        aspectRatio: String = "9:16",
        durationSeconds: Int = 6,
        languageCode: String = "hi"
    ): AiGenerationResult {
        ensureWelcomeBonus()

        val cleanedRaw = promptBuilder.sanitizePrompt(rawPrompt)
        val enhancedPrompt = promptBuilder.buildPrompt(
            userPrompt = cleanedRaw,
            mode = mode,
            style = style,
            aspectRatio = aspectRatio,
            languageCode = languageCode
        )

        val request = generatorEngine.buildNormalizedRequest(
            prompt = enhancedPrompt.ifBlank { cleanedRaw },
            mode = mode,
            sourceImageUri = sourceImageUri,
            aspectRatio = aspectRatio,
            durationSeconds = durationSeconds,
            languageCode = languageCode
        )

        val validationError = generatorEngine.validateRequest(request)
        if (validationError != null) {
            val failed = AiGenerationResult(
                requestId = request.requestId,
                status = AiGenerationStatus.FAILED,
                progressPercent = 0,
                outputUri = null,
                creditsUsed = 0,
                errorMessage = validationError
            )
            _activeResult.value = failed
            recordEntry(request, failed)
            return failed
        }

        if (!creditManager.canAfford(request.creditCost)) {
            val insufficient = AiGenerationResult(
                requestId = request.requestId,
                status = AiGenerationStatus.FAILED,
                progressPercent = 0,
                outputUri = null,
                creditsUsed = 0,
                errorMessage = "Insufficient AI credits. Required: ${request.creditCost}"
            )
            _activeResult.value = insufficient
            recordEntry(request, insufficient)
            return insufficient
        }

        _activeResult.value = AiGenerationResult(
            requestId = request.requestId,
            status = AiGenerationStatus.QUEUED,
            progressPercent = 5,
            outputUri = null,
            creditsUsed = 0,
            errorMessage = null
        )

        val result = generatorEngine.generateVideo(request) { progress, status ->
            _activeResult.value = AiGenerationResult(
                requestId = request.requestId,
                status = status,
                progressPercent = progress,
                outputUri = null,
                creditsUsed = 0,
                errorMessage = null
            )
        }

        val finalResult = if (result.status == AiGenerationStatus.COMPLETED) {
            val charged = creditManager.consumeCredits(
                amount = request.creditCost,
                reason = "AI ${mode.name} (${request.durationSeconds}s)"
            )
            if (charged) {
                result.copy(creditsUsed = request.creditCost)
            } else {
                result.copy(
                    status = AiGenerationStatus.FAILED,
                    outputUri = null,
                    creditsUsed = 0,
                    errorMessage = "Credit deduction failed"
                )
            }
        } else {
            result
        }

        _activeResult.value = finalResult
        recordEntry(request, finalResult)
        return finalResult
    }

    fun applyPlanPurchase(plan: CreditPlan): AiCreditState {
        return creditManager.applyPurchasedPlan(plan)
    }

    fun clearHistory() {
        _history.value = emptyList()
    }

    private fun recordEntry(request: AiGenerationRequest, result: AiGenerationResult) {
        val entry = AiGenerationHistoryEntry(
            request = request,
            result = result
        )
        _history.value = listOf(entry) + _history.value
    }
}
