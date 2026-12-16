package com.djgyansingh.videomasterai.effects

import android.graphics.ColorMatrix
import com.djgyansingh.videomasterai.model.ColorGradingParams
import kotlin.math.abs
import kotlin.math.pow

enum class ColorPreset(val label: String) {
    DEFAULT("Reset / Original"),
    CINEMATIC_TEAL_ORANGE("Teal & Orange"),
    MOODY_DARK("Moody Dark"),
    VIVID_REELS("Vivid Reels"),
    GOLDEN_HOUR("Golden Hour"),
    MONOCHROME("B&W Contrast")
}

class ColorGradingEngine {

    fun sanitize(params: ColorGradingParams): ColorGradingParams {
        return ColorGradingParams(
            exposure = params.exposure.coerceIn(-2.0f, 2.0f),
            contrast = params.contrast.coerceIn(0.0f, 2.0f),
            saturation = params.saturation.coerceIn(0.0f, 2.0f),
            temperature = params.temperature.coerceIn(-1.0f, 1.0f),
            tint = params.tint.coerceIn(-1.0f, 1.0f),
            highlights = params.highlights.coerceIn(-1.0f, 1.0f),
            shadows = params.shadows.coerceIn(-1.0f, 1.0f),
            vignette = params.vignette.coerceIn(0.0f, 1.0f),
            lutName = params.lutName?.trim()?.takeIf { it.isNotEmpty() }
        )
    }

    fun presetParams(preset: ColorPreset): ColorGradingParams {
        return when (preset) {
            ColorPreset.DEFAULT -> ColorGradingParams()
            ColorPreset.CINEMATIC_TEAL_ORANGE -> ColorGradingParams(
                exposure = 0.1f,
                contrast = 1.18f,
                saturation = 1.12f,
                temperature = 0.25f,
                tint = -0.05f,
                highlights = -0.15f,
                shadows = 0.12f,
                vignette = 0.25f,
                lutName = "teal_orange_3d"
            )
            ColorPreset.MOODY_DARK -> ColorGradingParams(
                exposure = -0.25f,
                contrast = 1.28f,
                saturation = 0.78f,
                temperature = -0.2f,
                tint = 0.05f,
                highlights = -0.25f,
                shadows = -0.2f,
                vignette = 0.45f,
                lutName = "moody_cinema"
            )
            ColorPreset.VIVID_REELS -> ColorGradingParams(
                exposure = 0.15f,
                contrast = 1.22f,
                saturation = 1.38f,
                temperature = 0.1f,
                tint = 0.0f,
                highlights = 0.1f,
                shadows = 0.1f,
                vignette = 0.15f,
                lutName = null
            )
            ColorPreset.GOLDEN_HOUR -> ColorGradingParams(
                exposure = 0.2f,
                contrast = 1.1f,
                saturation = 1.2f,
                temperature = 0.65f,
                tint = 0.12f,
                highlights = 0.15f,
                shadows = 0.08f,
                vignette = 0.2f,
                lutName = "golden_warm"
            )
            ColorPreset.MONOCHROME -> ColorGradingParams(
                exposure = 0.0f,
                contrast = 1.35f,
                saturation = 0.0f,
                temperature = 0.0f,
                tint = 0.0f,
                highlights = 0.1f,
                shadows = -0.15f,
                vignette = 0.3f,
                lutName = "bw_film"
            )
        }
    }

    fun buildColorMatrix(rawParams: ColorGradingParams): ColorMatrix {
        val p = sanitize(rawParams)
        val result = ColorMatrix()

        // 1. Exposure (EV scale: 2^exposure)
        val exposureScale = 2.0.pow(p.exposure.toDouble()).toFloat()
        val exposureMatrix = ColorMatrix().apply {
            setScale(exposureScale, exposureScale, exposureScale, 1f)
        }
        result.postConcat(exposureMatrix)

        // 2. Contrast around midpoint (0.5 in 0..1 normalized space -> 128 in 0..255)
        val contrastScale = p.contrast
        val contrastTranslate = (-0.5f * contrastScale + 0.5f) * 255f
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                contrastScale, 0f, 0f, 0f, contrastTranslate,
                0f, contrastScale, 0f, 0f, contrastTranslate,
                0f, 0f, contrastScale, 0f, contrastTranslate,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(contrastMatrix)

        // 3. Temperature & Tint shift
        val tempOffset = p.temperature * 28f
        val tintOffset = p.tint * 24f
        val shadowLift = p.shadows * 18f
        val highlightShift = p.highlights * 18f

        val redShift = tempOffset + highlightShift * 0.5f + shadowLift * 0.35f
        val greenShift = tintOffset + highlightShift * 0.5f + shadowLift * 0.35f
        val blueShift = -tempOffset + highlightShift * 0.5f + shadowLift * 0.35f

        val toneMatrix = ColorMatrix(
            floatArrayOf(
                1f, 0f, 0f, 0f, redShift,
                0f, 1f, 0f, 0f, greenShift,
                0f, 0f, 1f, 0f, blueShift,
                0f, 0f, 0f, 1f, 0f
            )
        )
        result.postConcat(toneMatrix)

        // 4. Saturation
        val saturationMatrix = ColorMatrix().apply {
            setSaturation(p.saturation)
        }
        result.postConcat(saturationMatrix)

        return result
    }

    fun hasActiveAdjustments(params: ColorGradingParams): Boolean {
        val p = sanitize(params)
        return abs(p.exposure) > 0.001f ||
            abs(p.contrast - 1f) > 0.001f ||
            abs(p.saturation - 1f) > 0.001f ||
            abs(p.temperature) > 0.001f ||
            abs(p.tint) > 0.001f ||
            abs(p.highlights) > 0.001f ||
            abs(p.shadows) > 0.001f ||
            p.vignette > 0.001f ||
            p.lutName != null
    }
}
