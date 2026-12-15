package com.djgyansingh.videomasterai.effects

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.djgyansingh.videomasterai.model.ColorGradingParams
import kotlin.math.max
import kotlin.math.min

class ColorGradingProcessor {

    fun buildColorMatrix(params: ColorGradingParams): ColorMatrix {
        val matrix = ColorMatrix()

        // 1. Exposure (-2.0f to +2.0f -> brightness offset)
        val exposureOffset = (params.exposure.coerceIn(-2f, 2f) / 2f) * 120f
        if (exposureOffset != 0f) {
            val exposureMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, exposureOffset,
                    0f, 1f, 0f, 0f, exposureOffset,
                    0f, 0f, 1f, 0f, exposureOffset,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(exposureMatrix)
        }

        // 2. Contrast (0.0f to 2.0f around 128 midpoint)
        val c = params.contrast.coerceIn(0f, 2f)
        if (c != 1f) {
            val translate = (-0.5f * c + 0.5f) * 255f
            val contrastMatrix = ColorMatrix(
                floatArrayOf(
                    c, 0f, 0f, 0f, translate,
                    0f, c, 0f, 0f, translate,
                    0f, 0f, c, 0f, translate,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(contrastMatrix)
        }

        // 3. Saturation (0.0f to 2.0f)
        val s = params.saturation.coerceIn(0f, 2f)
        if (s != 1f) {
            val satMatrix = ColorMatrix().apply { setSaturation(s) }
            matrix.postConcat(satMatrix)
        }

        // 4. Temperature (-1.0f cool to +1.0f warm) & Tint (-1.0f to +1.0f)
        val temp = params.temperature.coerceIn(-1f, 1f)
        val tint = params.tint.coerceIn(-1f, 1f)
        if (temp != 0f || tint != 0f) {
            val rScale = 1f + temp * 0.25f + tint * 0.10f
            val gScale = 1f - tint * 0.20f
            val bScale = 1f - temp * 0.25f + tint * 0.10f
            val tempTintMatrix = ColorMatrix(
                floatArrayOf(
                    rScale, 0f, 0f, 0f, 0f,
                    0f, gScale, 0f, 0f, 0f,
                    0f, 0f, bScale, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(tempTintMatrix)
        }

        // 5. Highlights & Shadows lift/gain approximation
        val highlights = params.highlights.coerceIn(-1f, 1f)
        val shadows = params.shadows.coerceIn(-1f, 1f)
        if (highlights != 0f || shadows != 0f) {
            val shadowLift = shadows * 35f
            val highlightScale = 1f + highlights * 0.2f
            val toneMatrix = ColorMatrix(
                floatArrayOf(
                    highlightScale, 0f, 0f, 0f, shadowLift,
                    0f, highlightScale, 0f, 0f, shadowLift,
                    0f, 0f, highlightScale, 0f, shadowLift,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(toneMatrix)
        }

        return matrix
    }

    fun createColorFilter(params: ColorGradingParams): ColorMatrixColorFilter {
        return ColorMatrixColorFilter(buildColorMatrix(params))
    }

    fun normalizeParams(params: ColorGradingParams): ColorGradingParams {
        return params.copy(
            exposure = params.exposure.coerceIn(-2f, 2f),
            contrast = params.contrast.coerceIn(0f, 2f),
            saturation = params.saturation.coerceIn(0f, 2f),
            temperature = params.temperature.coerceIn(-1f, 1f),
            tint = params.tint.coerceIn(-1f, 1f),
            highlights = params.highlights.coerceIn(-1f, 1f),
            shadows = params.shadows.coerceIn(-1f, 1f),
            vignette = max(0f, min(1f, params.vignette))
        )
    }
}
