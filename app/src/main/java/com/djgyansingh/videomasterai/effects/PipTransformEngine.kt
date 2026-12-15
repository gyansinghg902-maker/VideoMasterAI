package com.djgyansingh.videomasterai.effects

import com.djgyansingh.videomasterai.model.AnimatableProperty
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.PipTransform
import com.djgyansingh.videomasterai.engine.KeyframeEngine
import kotlin.math.max
import kotlin.math.min

data class EvaluatedPipTransform(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val alpha: Float = 1f,
    val cornerRadiusPx: Float = 0f
)

class PipTransformEngine(
    private val keyframeEngine: KeyframeEngine = KeyframeEngine()
) {

    fun evaluateAt(
        clip: Clip,
        clipLocalTimeMs: Long
    ): EvaluatedPipTransform {
        val base: PipTransform = clip.pipTransform ?: PipTransform()

        val evaluatedX = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_X,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = base.offsetX
        )

        val evaluatedY = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_Y,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = base.offsetY
        )

        val evaluatedScale = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_SCALE,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = base.scale
        )

        val evaluatedRotation = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_ROTATION,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = base.rotationDegrees
        )

        val evaluatedAlpha = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.OPACITY,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = base.alpha
        )

        return normalizeTransform(
            EvaluatedPipTransform(
                offsetX = evaluatedX,
                offsetY = evaluatedY,
                scale = evaluatedScale,
                rotationDegrees = evaluatedRotation,
                alpha = evaluatedAlpha,
                cornerRadiusPx = base.cornerRadiusPx
            )
        )
    }

    fun normalizeTransform(transform: EvaluatedPipTransform): EvaluatedPipTransform {
        return transform.copy(
            offsetX = max(-1f, min(1f, transform.offsetX)),
            offsetY = max(-1f, min(1f, transform.offsetY)),
            scale = transform.scale.coerceIn(0.05f, 5.0f),
            rotationDegrees = ((transform.rotationDegrees % 360f) + 360f) % 360f,
            alpha = transform.alpha.coerceIn(0f, 1f),
            cornerRadiusPx = max(0f, transform.cornerRadiusPx)
        )
    }

    fun applyPresetCorner(
        current: PipTransform,
        corner: PipCornerPreset,
        margin: Float = 0.72f
    ): PipTransform {
        val m = margin.coerceIn(0.1f, 0.9f)
        return when (corner) {
            PipCornerPreset.TOP_LEFT -> current.copy(offsetX = -m, offsetY = -m)
            PipCornerPreset.TOP_RIGHT -> current.copy(offsetX = m, offsetY = -m)
            PipCornerPreset.BOTTOM_LEFT -> current.copy(offsetX = -m, offsetY = m)
            PipCornerPreset.BOTTOM_RIGHT -> current.copy(offsetX = m, offsetY = m)
            PipCornerPreset.CENTER -> current.copy(offsetX = 0f, offsetY = 0f)
        }
    }
}

enum class PipCornerPreset {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    CENTER
}
