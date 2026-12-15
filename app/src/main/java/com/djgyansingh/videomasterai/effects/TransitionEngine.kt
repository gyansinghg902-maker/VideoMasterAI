package com.djgyansingh.videomasterai.effects

import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.TransitionConfig
import com.djgyansingh.videomasterai.model.TransitionType

data class ActiveTransitionState(
    val type: TransitionType = TransitionType.NONE,
    val progress: Float = 0f,
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val translationXRatio: Float = 0f,
    val flashIntensity: Float = 0f
)

class TransitionEngine {

    fun defaultDurationMs(type: TransitionType): Long {
        return when (type) {
            TransitionType.NONE -> 0L
            TransitionType.DISSOLVE -> 400L
            TransitionType.ZOOM_IN -> 350L
            TransitionType.SLIDE_LEFT -> 300L
            TransitionType.GLITCH -> 220L
            TransitionType.PURPLE_FLASH -> 250L
        }
    }

    fun createTransition(
        type: TransitionType,
        durationMs: Long? = null
    ): TransitionConfig? {
        if (type == TransitionType.NONE) return null
        val safeDuration = (durationMs ?: defaultDurationMs(type)).coerceIn(80L, 2_000L)
        return TransitionConfig(
            type = type,
            durationMs = safeDuration
        )
    }

    fun evaluateIncomingTransition(
        clip: Clip,
        clipLocalTimeMs: Long
    ): ActiveTransitionState {
        val config = clip.incomingTransition ?: return ActiveTransitionState()
        if (config.type == TransitionType.NONE || config.durationMs <= 0L) {
            return ActiveTransitionState()
        }
        if (clipLocalTimeMs < 0L || clipLocalTimeMs > config.durationMs) {
            return ActiveTransitionState()
        }

        val progress = (clipLocalTimeMs.toFloat() / config.durationMs.toFloat()).coerceIn(0f, 1f)
        return computeStateForProgress(config.type, progress, isIncoming = true)
    }

    fun evaluateOutgoingTransition(
        clip: Clip,
        clipLocalTimeMs: Long
    ): ActiveTransitionState {
        val config = clip.outgoingTransition ?: return ActiveTransitionState()
        if (config.type == TransitionType.NONE || config.durationMs <= 0L) {
            return ActiveTransitionState()
        }
        val startOffset = (clip.durationMs - config.durationMs).coerceAtLeast(0L)
        if (clipLocalTimeMs < startOffset || clipLocalTimeMs > clip.durationMs) {
            return ActiveTransitionState()
        }

        val progress = ((clipLocalTimeMs - startOffset).toFloat() / config.durationMs.toFloat())
            .coerceIn(0f, 1f)
        return computeStateForProgress(config.type, progress, isIncoming = false)
    }

    private fun computeStateForProgress(
        type: TransitionType,
        progress: Float,
        isIncoming: Boolean
    ): ActiveTransitionState {
        val p = progress.coerceIn(0f, 1f)
        return when (type) {
            TransitionType.NONE -> ActiveTransitionState(progress = p)

            TransitionType.DISSOLVE -> ActiveTransitionState(
                progress = p,
                alpha = if (isIncoming) p else (1f - p)
            )

            TransitionType.ZOOM_IN -> ActiveTransitionState(
                progress = p,
                scale = if (isIncoming) (0.75f + 0.25f * p) else (1.0f + 0.35f * p),
                alpha = if (isIncoming) p else (1f - p)
            )

            TransitionType.SLIDE_LEFT -> ActiveTransitionState(
                progress = p,
                translationXRatio = if (isIncoming) (1f - p) else (-p),
                alpha = 1f
            )

            TransitionType.GLITCH -> {
                val pulse = kotlin.math.sin(p * Math.PI * 6.0).toFloat()
                ActiveTransitionState(
                    progress = p,
                    translationXRatio = pulse * 0.06f * (1f - p),
                    alpha = if (isIncoming) p else (1f - p * 0.6f),
                    flashIntensity = kotlin.math.abs(pulse) * 0.25f
                )
            }

            TransitionType.PURPLE_FLASH -> {
                val peak = 1f - kotlin.math.abs(2f * p - 1f)
                ActiveTransitionState(
                    progress = p,
                    alpha = if (isIncoming) (0.3f + 0.7f * p) else (1f - 0.7f * p),
                    flashIntensity = peak.coerceIn(0f, 1f)
                )
            }
        }
    }
}
