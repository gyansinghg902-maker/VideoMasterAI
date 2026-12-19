
package com.djgyansingh.videomasterai.effects

import com.djgyansingh.videomasterai.engine.KeyframeEngine
import com.djgyansingh.videomasterai.model.AnimatableProperty
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.PipTransform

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

        val base = clip.pipTransform ?: PipTransform()
        val safeTime = clipLocalTimeMs.coerceAtLeast(0L)

        val evaluatedX = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_X,
            clipLocalTimeMs = safeTime,
            defaultValue = base.offsetX
        )

        val evaluatedY = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_Y,
            clipLocalTimeMs = safeTime,
            defaultValue = base.offsetY
        )

        val evaluatedScale = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_SCALE,
            clipLocalTimeMs = safeTime,
            defaultValue = base.scale
        )

        val evaluatedRotation = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_ROTATION,
            clipLocalTimeMs = safeTime,
            defaultValue = base.rotationDegrees
        )

        val evaluatedAlpha = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.OPACITY,
            clipLocalTimeMs = safeTime,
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

    fun normalizeTransform(
        transform: EvaluatedPipTransform
    ): EvaluatedPipTransform {

        val safeX = transform.offsetX
            .takeIf { it.isFinite() } ?: 0f

        val safeY = transform.offsetY
            .takeIf { it.isFinite() } ?: 0f

        val safeScale = transform.scale
            .takeIf { it.isFinite() } ?: 1f

        val safeRotation = transform.rotationDegrees
            .takeIf { it.isFinite() } ?: 0f

        val safeAlpha = transform.alpha
            .takeIf { it.isFinite() } ?: 1f

        val safeCornerRadius = transform.cornerRadiusPx
            .takeIf { it.isFinite() } ?: 0f

        return transform.copy(
            offsetX = safeX.coerceIn(-1f, 1f),
            offsetY = safeY.coerceIn(-1f, 1f),
            scale = safeScale.coerceIn(0.05f, 5f),
            rotationDegrees = normalizeRotation(safeRotation),
            alpha = safeAlpha.coerceIn(0f, 1f),
            cornerRadiusPx = safeCornerRadius.coerceAtLeast(0f)
        )
    }

    private fun normalizeRotation(rotation: Float): Float {
        return ((rotation % 360f) + 360f) % 360f
    }

    fun applyPresetCorner(
        current: PipTransform,
        corner: PipCornerPreset,
        margin: Float = 0.72f
    ): PipTransform {

        val safeMargin = margin
            .takeIf { it.isFinite() }
            ?.coerceIn(0.1f, 0.9f)
            ?: 0.72f

        val updated = when (corner) {

            PipCornerPreset.TOP_LEFT ->
                current.copy(
                    offsetX = -safeMargin,
                    offsetY = -safeMargin
                )

            PipCornerPreset.TOP_RIGHT ->
                current.copy(
                    offsetX = safeMargin,
                    offsetY = -safeMargin
                )

            PipCornerPreset.BOTTOM_LEFT ->
                current.copy(
                    offsetX = -safeMargin,
                    offsetY = safeMargin
                )

            PipCornerPreset.BOTTOM_RIGHT ->
                current.copy(
                    offsetX = safeMargin,
                    offsetY = safeMargin
                )

            PipCornerPreset.CENTER ->
                current.copy(
                    offsetX = 0f,
                    offsetY = 0f
                )
        }

        return updated.copy(
            offsetX = updated.offsetX.coerceIn(-1f, 1f),
            offsetY = updated.offsetY.coerceIn(-1f, 1f)
        )
    }
}

enum class PipCornerPreset {
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    CENTER
}
