package com.djgyansingh.videomasterai.effects

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.ColorGradingParams

enum class VideoEffectPreset {
    NONE,
    VINTAGE_FILM,
    CINEMATIC_TEAL_ORANGE,
    NOIR_BW,
    VIBRANT_REEL,
    SOFT_GLOW,
    GLITCH_PULSE
}

data class ActiveClipEffect(
    val preset: VideoEffectPreset = VideoEffectPreset.NONE,
    val intensity: Float = 1.0f,
    val colorMatrixFilter: ColorMatrixColorFilter? = null
)

class VideoEffectsEngine(
    private val colorGradingProcessor: ColorGradingProcessor = ColorGradingProcessor()
) {

    fun gradingParamsForPreset(preset: VideoEffectPreset): ColorGradingParams {
        return when (preset) {
            VideoEffectPreset.NONE -> ColorGradingParams()
            VideoEffectPreset.VINTAGE_FILM -> ColorGradingParams(
                exposure = 0.08f,
                contrast = 1.12f,
                saturation = 0.78f,
                temperature = 0.25f,
                tint = 0.05f,
                highlights = -0.15f,
                shadows = 0.12f,
                vignette = 0.35f
            )
            VideoEffectPreset.CINEMATIC_TEAL_ORANGE -> ColorGradingParams(
                exposure = 0.05f,
                contrast = 1.22f,
                saturation = 1.18f,
                temperature = 0.35f,
                tint = -0.10f,
                highlights = 0.10f,
                shadows = -0.18f,
                vignette = 0.25f
            )
            VideoEffectPreset.NOIR_BW -> ColorGradingParams(
                exposure = 0.0f,
                contrast = 1.35f,
                saturation = 0.0f,
                temperature = 0.0f,
                tint = 0.0f,
                highlights = 0.15f,
                shadows = -0.25f,
                vignette = 0.45f
            )
            VideoEffectPreset.VIBRANT_REEL -> ColorGradingParams(
                exposure = 0.12f,
                contrast = 1.18f,
                saturation = 1.45f,
                temperature = 0.12f,
                tint = 0.04f,
                highlights = 0.12f,
                shadows = 0.08f,
                vignette = 0.10f
            )
            VideoEffectPreset.SOFT_GLOW -> ColorGradingParams(
                exposure = 0.18f,
                contrast = 0.90f,
                saturation = 1.08f,
                temperature = 0.10f,
                tint = 0.08f,
                highlights = 0.25f,
                shadows = 0.20f,
                vignette = 0.15f
            )
            VideoEffectPreset.GLITCH_PULSE -> ColorGradingParams(
                exposure = 0.10f,
                contrast = 1.30f,
                saturation = 1.35f,
                temperature = -0.30f,
                tint = 0.28f,
                highlights = 0.20f,
                shadows = -0.10f,
                vignette = 0.20f
            )
        }
    }

    fun resolveEffectForClip(
        clip: Clip,
        preset: VideoEffectPreset = VideoEffectPreset.NONE,
        intensity: Float = 1.0f
    ): ActiveClipEffect {
        val clampedIntensity = intensity.coerceIn(0f, 1f)
        val presetGrading = gradingParamsForPreset(preset)
        val blendedGrading = blendGrading(
            base = colorGradingProcessor.normalizeParams(clip.colorGrading),
            target = presetGrading,
            weight = clampedIntensity
        )
        val filter = colorGradingProcessor.createColorFilter(blendedGrading)
        return ActiveClipEffect(
            preset = preset,
            intensity = clampedIntensity,
            colorMatrixFilter = filter
        )
    }

    fun createScaledMatrix(matrix: ColorMatrix, intensity: Float): ColorMatrix {
        val t = intensity.coerceIn(0f, 1f)
        if (t == 1f) return matrix
        val identity = ColorMatrix()
        val src = matrix.array
        val dst = identity.array
        val result = FloatArray(20) { idx ->
            dst[idx] + (src[idx] - dst[idx]) * t
        }
        return ColorMatrix(result)
    }

    private fun blendGrading(
        base: ColorGradingParams,
        target: ColorGradingParams,
        weight: Float
    ): ColorGradingParams {
        val w = weight.coerceIn(0f, 1f)
        fun lerp(a: Float, b: Float): Float = a + (b - a) * w
        return ColorGradingParams(
            exposure = lerp(base.exposure, target.exposure),
            contrast = lerp(base.contrast, target.contrast),
            saturation = lerp(base.saturation, target.saturation),
            temperature = lerp(base.temperature, target.temperature),
            tint = lerp(base.tint, target.tint),
            highlights = lerp(base.highlights, target.highlights),
            shadows = lerp(base.shadows, target.shadows),
            vignette = lerp(base.vignette, target.vignette)
        )
    }
}
