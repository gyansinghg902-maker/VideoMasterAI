package com.djgyansingh.videomasterai.effects

import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.TransitionConfig
import com.djgyansingh.videomasterai.model.TransitionType

data class ActiveTransitionState(
    val type: TransitionType = TransitionType.CUT,
    val progress: Float = 0f,
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val translationXRatio: Float = 0f,
    val translationYRatio: Float = 0f,
    val flashIntensity: Float = 0f
)

class TransitionEngine {

    fun defaultDurationMs(type: TransitionType): Long {
        return when (type) {
            TransitionType.CUT -> 0L
            TransitionType.DISSOLVE,
            TransitionType.CROSS_DISSOLVE,
            TransitionType.DIP_TO_COLOR,
            TransitionType.FADE_BLACK,
            TransitionType.FADE_WHITE -> 400L
            TransitionType.ZOOM_IN,
            TransitionType.ZOOM_OUT,
            TransitionType.WARP_ZOOM -> 350L
            TransitionType.SLIDE_LEFT,
            TransitionType.SLIDE_RIGHT,
            TransitionType.SLIDE_UP,
            TransitionType.SLIDE_DOWN,
            TransitionType.WIPE_LEFT,
            TransitionType.WIPE_RIGHT -> 300L
            TransitionType.GLITCH,
            TransitionType.RGB_SPLIT,
            TransitionType.DIGITAL_NOISE,
            TransitionType.FLASH_IN,
            TransitionType.PURPLE_FLASH,
            TransitionType.STROBE_FLASH -> 250L
            else -> type.defaultDurationMs
        }
    }

    fun createTransition(
        type: TransitionType,
        durationMs: Long? = null,
        intensity: Float = 1f,
        snapToBeat: Boolean = false
    ): TransitionConfig? {
        if (type == TransitionType.CUT) return null
        val safeDuration = (durationMs ?: defaultDurationMs(type)).coerceIn(80L, 2_000L)
        return TransitionConfig(
            type = type,
            durationMs = safeDuration,
            intensity = intensity.coerceIn(0f, 2f),
            snapToBeat = snapToBeat
        )
    }

    fun evaluateIncomingTransition(
        clip: Clip,
        clipLocalTimeMs: Long
    ): ActiveTransitionState {
        val config = clip.incomingTransition ?: return ActiveTransitionState()
        if (config.type == TransitionType.CUT || config.durationMs <= 0L) {
            return ActiveTransitionState()
        }
        if (clipLocalTimeMs < 0L || clipLocalTimeMs > config.durationMs) {
            return ActiveTransitionState()
        }

        val progress = (clipLocalTimeMs.toFloat() / config.durationMs.toFloat()).coerceIn(0f, 1f)
        return computeStateForProgress(
            type = config.type,
            progress = progress,
            isIncoming = true,
            intensity = config.intensity.coerceIn(0f, 2f)
        )
    }

    fun evaluateOutgoingTransition(
        clip: Clip,
        clipLocalTimeMs: Long
    ): ActiveTransitionState {
        val config = clip.outgoingTransition ?: return ActiveTransitionState()
        if (config.type == TransitionType.CUT || config.durationMs <= 0L) {
            return ActiveTransitionState()
        }
        val startOffset = (clip.durationMs - config.durationMs).coerceAtLeast(0L)
        if (clipLocalTimeMs < startOffset || clipLocalTimeMs > clip.durationMs) {
            return ActiveTransitionState()
        }

        val progress = ((clipLocalTimeMs - startOffset).toFloat() / config.durationMs.toFloat())
            .coerceIn(0f, 1f)
        return computeStateForProgress(
            type = config.type,
            progress = progress,
            isIncoming = false,
            intensity = config.intensity.coerceIn(0f, 2f)
        )
    }

    private fun computeStateForProgress(
        type: TransitionType,
        progress: Float,
        isIncoming: Boolean,
        intensity: Float
    ): ActiveTransitionState {
        val p = progress.coerceIn(0f, 1f)
        val peak = 1f - kotlin.math.abs(2f * p - 1f)

        return when (type) {
            TransitionType.CUT -> ActiveTransitionState(progress = p)

            TransitionType.DISSOLVE,
            TransitionType.CROSS_DISSOLVE,
            TransitionType.DIP_TO_COLOR,
            TransitionType.FADE_BLACK,
            TransitionType.FADE_WHITE -> ActiveTransitionState(
                progress = p,
                alpha = if (isIncoming) p else (1f - p)
            )

            TransitionType.ZOOM_IN,
            TransitionType.WARP_ZOOM -> ActiveTransitionState(
                progress = p,
                scale = if (isIncoming) {
                    (1f - 0.25f * intensity * (1f - p)).coerceAtLeast(0.1f)
                } else {
                    (1f + 0.35f * intensity * p).coerceAtLeast(0.1f)
                },
                alpha = if (isIncoming) p else (1f - p)
            )

            TransitionType.ZOOM_OUT -> ActiveTransitionState(
                progress = p,
                scale = if (isIncoming) {
                    (1f + 0.35f * intensity * (1f - p)).coerceAtLeast(0.1f)
                } else {
                    (1f - 0.25f * intensity * p).coerceAtLeast(0.1f)
                },
                alpha = if (isIncoming) p else (1f - p)
            )

            TransitionType.SLIDE_LEFT,
            TransitionType.WIPE_LEFT -> ActiveTransitionState(
                progress = p,
                translationXRatio = if (isIncoming) (1f - p) * intensity else (-p) * intensity,
                alpha = 1f
            )

            TransitionType.SLIDE_RIGHT,
            TransitionType.WIPE_RIGHT -> ActiveTransitionState(
                progress = p,
                translationXRatio = if (isIncoming) -(1f - p) * intensity else (p) * intensity,
                alpha = 1f
            )

            TransitionType.SLIDE_UP -> ActiveTransitionState(
                progress = p,
                translationYRatio = if (isIncoming) (1f - p) * intensity else (-p) * intensity,
                alpha = 1f
            )

            TransitionType.SLIDE_DOWN -> ActiveTransitionState(
                progress = p,
                translationYRatio = if (isIncoming) -(1f - p) * intensity else (p) * intensity,
                alpha = 1f
            )

            TransitionType.GLITCH,
            TransitionType.RGB_SPLIT,
            TransitionType.DIGITAL_NOISE -> {
                val pulse = kotlin.math.sin(p * Math.PI * 6.0).toFloat()
                ActiveTransitionState(
                    progress = p,
                    translationXRatio = pulse * 0.06f * intensity * (1f - p),
                    alpha = if (isIncoming) p else (1f - p * 0.6f),
                    flashIntensity = (kotlin.math.abs(pulse) * 0.25f * intensity).coerceIn(0f, 1f)
                )
            }

            TransitionType.FLASH_IN,
            TransitionType.PURPLE_FLASH,
            TransitionType.STROBE_FLASH -> ActiveTransitionState(
                progress = p,
                alpha = if (isIncoming) (0.3f + 0.7f * p) else (1f - 0.7f * p),
                flashIntensity = (peak * intensity).coerceIn(0f, 1f)
            )

            else -> ActiveTransitionState(
                progress = p,
                scale = (1f + 0.1f * intensity * peak).coerceAtLeast(0.1f),
                alpha = if (isIncoming) (0.5f + 0.5f * p) else (1f - 0.5f * p),
                flashIntensity = (0.15f * intensity * peak).coerceIn(0f, 1f)
            )
        }
    }
}
