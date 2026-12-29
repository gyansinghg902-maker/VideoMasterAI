
package com.djgyansingh.videomasterai.ai

import com.djgyansingh.videomasterai.model.AiGenerationMode
import com.djgyansingh.videomasterai.model.AiGenerationRequest
import com.djgyansingh.videomasterai.model.AiGenerationResult
import com.djgyansingh.videomasterai.model.AiGenerationStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AiGenerationHistoryEntry(
    val request: AiGenerationRequest,
    val result: AiGenerationResult,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

class AiGenerationRepository(
    private val generatorEngine: AiVideoGeneratorEngine =
        AiVideoGeneratorEngine(),
    private val promptBuilder: AiPromptBuilder =
        AiPromptBuilder(),
    private val creditManager: AiCreditManager =
        AiCreditManager()
) {

    private val _history =
        MutableStateFlow<List<AiGenerationHistoryEntry>>(emptyList())

    val history: StateFlow<List<AiGenerationHistoryEntry>> =
        _history.asStateFlow()

    private val _activeResult =
        MutableStateFlow<AiGenerationResult?>(null)

    val activeResult: StateFlow<AiGenerationResult?> =
        _activeResult.asStateFlow()

    // Legacy local credit state is retained for UI compatibility.
    // Real generation credits are managed by the authenticated backend.
    val creditState: StateFlow<AiCreditState> =
        creditManager.creditState

    private val generationMutex = Mutex()

    fun ensureWelcomeBonus() {
        // Do not grant local credits for backend generation.
        // Backend owns the welcome bonus and credit balance.
    }

    suspend fun submitGeneration(
        rawPrompt: String,
        mode: AiGenerationMode =
            AiGenerationMode.TEXT_TO_VIDEO,
        style: AiVisualStyle =
            AiVisualStyle.CINEMATIC_REALISTIC,
        sourceImageUri: String? = null,
        aspectRatio: String = "9:16",
        durationSeconds: Int = 6,
        languageCode: String = "hi"
    ): AiGenerationResult = generationMutex.withLock {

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

        val validationError =
            generatorEngine.validateRequest(request)

        if (validationError != null) {
            return@withLock finishFailure(
                request,
                validationError
            )
        }

        _activeResult.value = AiGenerationResult(
            requestId = request.requestId,
            status = AiGenerationStatus.QUEUED,
            progressPercent = 5,
            outputUri = null,
            creditsUsed = 0,
            errorMessage = null
        )

        try {

            val result = generatorEngine.generateVideo(
                request
            ) { progress, status ->

                _activeResult.value = AiGenerationResult(
                    requestId = request.requestId,
                    status = status,
                    progressPercent = progress.coerceIn(0, 100),
                    outputUri = null,
                    creditsUsed = 0,
                    errorMessage = null
                )
            }

            val finalResult = when (result.status) {

                AiGenerationStatus.COMPLETED -> {
                    // Backend has already settled credits.
                    // Never deduct credits locally a second time.
                    result
                }

                else -> result.copy(
                    creditsUsed = 0
                )
            }

            _activeResult.value = finalResult
            recordEntry(request, finalResult)

            finalResult

        } catch (e: CancellationException) {

            val canceled = AiGenerationResult(
                requestId = request.requestId,
                status = AiGenerationStatus.CANCELLED,
                progressPercent = 0,
                outputUri = null,
                creditsUsed = 0,
                errorMessage = "Generation cancelled."
            )

            _activeResult.value = canceled
            recordEntry(request, canceled)

            throw e

        } catch (e: Exception) {

            finishFailure(
                request,
                e.message ?: "AI video generation failed."
            )
        }
    }

    private fun finishFailure(
        request: AiGenerationRequest,
        message: String
    ): AiGenerationResult {

        val failed = AiGenerationResult(
            requestId = request.requestId,
            status = AiGenerationStatus.FAILED,
            progressPercent = 0,
            outputUri = null,
            creditsUsed = 0,
            errorMessage = message
        )

        _activeResult.value = failed
        recordEntry(request, failed)

        return failed
    }

    fun applyPlanPurchase(
        plan: CreditPlan
    ): AiCreditState {
        // Legacy local purchase handling retained for compatibility.
        // Real purchases must be verified and settled by backend.
        return creditManager.applyPurchasedPlan(plan)
    }

    fun clearHistory() {
        _history.value = emptyList()
    }

    private fun recordEntry(
        request: AiGenerationRequest,
        result: AiGenerationResult
    ) {
        val entry = AiGenerationHistoryEntry(
            request = request,
            result = result
        )

        _history.value = listOf(entry) + _history.value
    }
}
