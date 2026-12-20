
package com.djgyansingh.videomasterai.effects

import android.graphics.ColorMatrix
import com.djgyansingh.videomasterai.engine.KeyframeEngine
import com.djgyansingh.videomasterai.model.AnimatableProperty
import com.djgyansingh.videomasterai.model.BlendMode
import com.djgyansingh.videomasterai.model.ChromaKeyConfig
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.ColorGradingParams
import com.djgyansingh.videomasterai.model.EffectItem
import com.djgyansingh.videomasterai.model.MaskConfig
import com.djgyansingh.videomasterai.model.PipTransform

data class EvaluatedFrameStyle(
    val clipId: String,
    val clipLocalTimeMs: Long,
    val posX: Float,
    val posY: Float,
    val scale: Float,
    val rotationDeg: Float,
    val opacity: Float,
    val blendMode: BlendMode,
    val colorMatrix: ColorMatrix,
    val maskUniforms: MaskUniforms,
    val chromaUniforms: ChromaKeyUniforms,
    val activeEffects: List<EffectItem>,
    val activeTransition: ActiveTransitionState
)

class EffectsPipeline(
    private val transitionEngine: TransitionEngine = TransitionEngine(),
    private val colorGradingEngine: ColorGradingEngine = ColorGradingEngine(),
    private val maskAndChromaRenderer: MaskAndChromaRenderer =
        MaskAndChromaRenderer(),
    private val keyframeEngine: KeyframeEngine = KeyframeEngine()
) {

    fun evaluateFrameStyle(
        clip: Clip,
        clipLocalTimeMs: Long,
        colorGradingParams: ColorGradingParams = ColorGradingParams()
    ): EvaluatedFrameStyle {

        val clampedTime = clipLocalTimeMs.coerceIn(
            0L,
            clip.durationMs.coerceAtLeast(0L)
        )

        val incoming = transitionEngine.evaluateIncomingTransition(
            clip,
            clampedTime
        )

        val outgoing = transitionEngine.evaluateOutgoingTransition(
            clip,
            clampedTime
        )

        val transition = when {
            incoming.progress > 0f -> incoming
            outgoing.progress > 0f -> outgoing
            else -> ActiveTransitionState()
        }

        val transform = clip.pipTransform ?: PipTransform()

        val basePosX = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.POS_X,
            clipLocalTimeMs = clampedTime,
            defaultValue = transform.offsetX
        )

        val basePosY = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.POS_Y,
            clipLocalTimeMs = clampedTime,
            defaultValue = transform.offsetY
        )

        val baseScale = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.SCALE,
            clipLocalTimeMs = clampedTime,
            defaultValue = transform.scale
        )

        val baseRotation = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.ROTATION_DEGREES,
            clipLocalTimeMs = clampedTime,
            defaultValue = transform.rotationDegrees
        )

        val baseOpacity = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.OPACITY,
            clipLocalTimeMs = clampedTime,
            defaultValue = transform.alpha
        )

        val finalPosX = basePosX + transition.translationXRatio
        val finalPosY = basePosY + transition.translationYRatio
        val finalScale = (baseScale * transition.scale).coerceIn(0.05f, 8f)
        val finalOpacity = (baseOpacity * transition.alpha).coerceIn(0f, 1f)

        val matrix = colorGradingEngine.buildColorMatrix(colorGradingParams)

        val maskUniforms = maskAndChromaRenderer.toMaskUniforms(
            MaskConfig()
        )

        val chromaUniforms = maskAndChromaRenderer.toChromaKeyUniforms(
            ChromaKeyConfig()
        )

        return EvaluatedFrameStyle(
            clipId = clip.id,
            clipLocalTimeMs = clampedTime,
            posX = finalPosX,
            posY = finalPosY,
            scale = finalScale,
            rotationDeg = baseRotation,
            opacity = finalOpacity,
            blendMode = BlendMode.NORMAL,
            colorMatrix = matrix,
            maskUniforms = maskUniforms,
            chromaUniforms = chromaUniforms,
            activeEffects = clip.appliedEffects,
            activeTransition = transition
        )
    }
}
