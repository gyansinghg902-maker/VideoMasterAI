
package com.djgyansingh.videomasterai.effects

import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.TransitionConfig
import com.djgyansingh.videomasterai.model.TransitionType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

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
            TransitionType.FADE,
            TransitionType.DISSOLVE -> 400L

            TransitionType.ZOOM_IN,
            TransitionType.ZOOM_OUT -> 350L

            TransitionType.SLIDE_LEFT,
            TransitionType.SLIDE_RIGHT,
            TransitionType.SLIDE_UP,
            TransitionType.SLIDE_DOWN,
            TransitionType.WIPE_LEFT,
            TransitionType.WIPE_RIGHT -> 300L

            TransitionType.GLITCH,
            TransitionType.FLASH -> 250L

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

        return TransitionConfig(
            type = type,
            durationMs = (durationMs ?: defaultDurationMs(type)).coerceAtLeast(0L),
            intensity = intensity.coerceIn(0f, 2f),
            snapToBeat = snapToBeat
        )
    }

    fun evaluateIncomingTransition(
        clip: Clip,
        elapsedMs: Long
    ): ActiveTransitionState {
        val config = clip.incomingTransition
            ?: return ActiveTransitionState()

        if (config.type == TransitionType.CUT || config.durationMs <= 0L) {
            return ActiveTransitionState()
        }

        val progress = (elapsedMs.toFloat() / config.durationMs)
            .coerceIn(0f, 1f)

        return computeStateForProgress(
            type = config.type,
            progress = progress,
            intensity = config.intensity,
            incoming = true
        )
    }

    fun evaluateOutgoingTransition(
        clip: Clip,
        elapsedMs: Long
    ): ActiveTransitionState {
        val config = clip.outgoingTransition
            ?: return ActiveTransitionState()

        if (config.type == TransitionType.CUT || config.durationMs <= 0L) {
            return ActiveTransitionState()
        }

        val remainingMs = (clip.durationMs - elapsedMs).coerceAtLeast(0L)
        val progress = (1f - remainingMs.toFloat() / config.durationMs)
            .coerceIn(0f, 1f)

        return computeStateForProgress(
            type = config.type,
            progress = progress,
            intensity = config.intensity,
            incoming = false
        )
    }

    fun computeStateForProgress(
        type: TransitionType,
        progress: Float,
        intensity: Float = 1f,
        incoming: Boolean = true
    ): ActiveTransitionState {
        val p = progress.coerceIn(0f, 1f)
        val amount = intensity.coerceIn(0f, 2f)

        val eased = (1f - cos(p * PI.toFloat())) / 2f
        val direction = if (incoming) 1f else -1f

        return when (type) {
            TransitionType.CUT -> ActiveTransitionState()

            TransitionType.FADE,
            TransitionType.DISSOLVE -> ActiveTransitionState(
                type = type,
                progress = p,
                alpha = if (incoming) p else 1f - p
            )

            TransitionType.ZOOM_IN -> ActiveTransitionState(
                type = type,
                progress = p,
                scale = if (incoming) {
                    1.25f - 0.25f * eased * amount
                } else {
                    1f + 0.25f * eased * amount
                },
                alpha = if (incoming) p else 1f - p
            )

            TransitionType.ZOOM_OUT -> ActiveTransitionState(
                type = type,
                progress = p,
                scale = if (incoming) {
                    0.75f + 0.25f * eased * amount
                } else {
                    1f - 0.25f * eased * amount
                },
                alpha = if (incoming) p else 1f - p
            )

            TransitionType.SLIDE_LEFT -> ActiveTransitionState(
                type = type,
                progress = p,
                translationXRatio = direction * (1f - eased) * amount
            )

            TransitionType.SLIDE_RIGHT -> ActiveTransitionState(
                type = type,
                progress = p,
                translationXRatio = -direction * (1f - eased) * amount
            )

            TransitionType.SLIDE_UP -> ActiveTransitionState(
                type = type,
                progress = p,
                translationYRatio = direction * (1f - eased) * amount
            )

            TransitionType.SLIDE_DOWN -> ActiveTransitionState(
                type = type,
                progress = p,
                translationYRatio = -direction * (1f - eased) * amount
            )

            TransitionType.WIPE_LEFT,
            TransitionType.WIPE_RIGHT -> ActiveTransitionState(
                type = type,
                progress = p,
                alpha = p
            )

            TransitionType.FLASH -> ActiveTransitionState(
                type = type,
                progress = p,
                flashIntensity = (sin(p * PI.toFloat()) * amount).coerceIn(0f, 1f)
            )

            TransitionType.GLITCH -> ActiveTransitionState(
                type = type,
                progress = p,
                alpha = if (p < 0.5f) 0.7f else 1f,
                translationXRatio = (1f - p) * 0.03f * amount
            )

            else -> ActiveTransitionState(
                type = type,
                progress = p,
                alpha = if (incoming) p else 1f - p
            )
        }
    }
}
