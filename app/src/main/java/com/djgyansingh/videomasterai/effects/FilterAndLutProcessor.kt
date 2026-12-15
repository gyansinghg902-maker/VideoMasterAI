package com.djgyansingh.videomasterai.effects

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.djgyansingh.videomasterai.model.Clip
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class FilterPreset(val displayName: String) {
    NONE("Original"),
    VIVID_POP("Vivid Pop"),
    WARM_SUNSET("Warm Sunset"),
    COOL_CYBER("Cool Cyber"),
    MATTE_CINEMA("Matte Cinema"),
    HIGH_CONTRAST_MONO("High Contrast Mono"),
    GOLDEN_HOUR("Golden Hour")
}

data class LutConfig(
    val name: String = "Identity",
    val strength: Float = 1.0f,
    val size: Int = 3,
    val tableRgb: FloatArray = createIdentityLut(3)
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as LutConfig
        return name == other.name &&
            strength == other.strength &&
            size == other.size &&
            tableRgb.contentEquals(other.tableRgb)
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + strength.hashCode()
        result = 31 * result + size
        result = 31 * result + tableRgb.contentHashCode()
        return result
    }

    companion object {
        fun createIdentityLut(size: Int): FloatArray {
            val safeSize = size.coerceIn(2, 16)
            val total = safeSize * safeSize * safeSize * 3
            val arr = FloatArray(total)
            var idx = 0
            for (b in 0 until safeSize) {
                val bf = b.toFloat() / (safeSize - 1)
                for (g in 0 until safeSize) {
                    val gf = g.toFloat() / (safeSize - 1)
                    for (r in 0 until safeSize) {
                        val rf = r.toFloat() / (safeSize - 1)
                        arr[idx++] = rf
                        arr[idx++] = gf
                        arr[idx++] = bf
                    }
                }
            }
            return arr
        }
    }
}

class FilterAndLutProcessor {

    fun buildFilterMatrix(preset: FilterPreset, intensity: Float = 1.0f): ColorMatrix {
        val k = intensity.coerceIn(0f, 1f)
        val baseMatrix = when (preset) {
            FilterPreset.NONE -> ColorMatrix()
            FilterPreset.VIVID_POP -> ColorMatrix(
                floatArrayOf(
                    1.22f, -0.04f, 0.0f, 0f, 6f,
                    -0.03f, 1.24f, -0.02f, 0f, 6f,
                    -0.02f, 0.0f, 1.26f, 0f, 8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.WARM_SUNSET -> ColorMatrix(
                floatArrayOf(
                    1.25f, 0.05f, -0.05f, 0f, 12f,
                    0.04f, 1.05f, -0.04f, 0f, 4f,
                    -0.08f, -0.05f, 0.85f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.COOL_CYBER -> ColorMatrix(
                floatArrayOf(
                    0.88f, 0.0f, 0.12f, 0f, -4f,
                    0.0f, 1.04f, 0.08f, 0f, 2f,
                    0.08f, 0.12f, 1.28f, 0f, 10f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.MATTE_CINEMA -> ColorMatrix(
                floatArrayOf(
                    0.92f, 0.03f, 0.02f, 0f, 22f,
                    0.02f, 0.90f, 0.02f, 0f, 20f,
                    0.02f, 0.03f, 0.94f, 0f, 24f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            FilterPreset.HIGH_CONTRAST_MONO -> {
                val gray = ColorMatrix().apply { setSaturation(0f) }
                val c = 1.45f
                val t = (-0.5f * c + 0.5f) * 255f
                val contrast = ColorMatrix(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                gray.postConcat(contrast)
                gray
            }
            FilterPreset.GOLDEN_HOUR -> ColorMatrix(
                floatArrayOf(
                    1.20f, 0.08f, -0.06f, 0f, 10f,
                    0.06f, 1.12f, -0.05f, 0f, 8f,
                    -0.10f, -0.04f, 0.82f, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        }

        if (k >= 1f) return baseMatrix
        val identity = ColorMatrix().array
        val target = baseMatrix.array
        return ColorMatrix(FloatArray(20) { i -> identity[i] + (target[i] - identity[i]) * k })
    }

    fun createColorFilter(preset: FilterPreset, intensity: Float = 1.0f): ColorMatrixColorFilter {
        return ColorMatrixColorFilter(buildFilterMatrix(preset, intensity))
    }

    fun applyLutToBitmap(source: Bitmap, lut: LutConfig): Bitmap {
        if (source.isRecycled) return source
        val strength = lut.strength.coerceIn(0f, 1f)
        if (strength <= 0f || lut.size < 2) {
            return source.copy(source.config ?: Bitmap.Config.ARGB_8888, false)
        }

        val width = source.width
        val height = source.height
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val maxIdx = lut.size - 1
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = Color.alpha(px)
            val rIn = Color.red(px) / 255f
            val gIn = Color.green(px) / 255f
            val bIn = Color.blue(px) / 255f

            val rIdx = (rIn * maxIdx).roundToInt().coerceIn(0, maxIdx)
            val gIdx = (gIn * maxIdx).roundToInt().coerceIn(0, maxIdx)
            val bIdx = (bIn * maxIdx).roundToInt().coerceIn(0, maxIdx)

            val lutOffset = ((bIdx * lut.size + gIdx) * lut.size + rIdx) * 3
            val rLut = lut.tableRgb.getOrElse(lutOffset) { rIn }
            val gLut = lut.tableRgb.getOrElse(lutOffset + 1) { gIn }
            val bLut = lut.tableRgb.getOrElse(lutOffset + 2) { bIn }

            val rOut = ((rIn + (rLut - rIn) * strength) * 255f).roundToInt().coerceIn(0, 255)
            val gOut = ((gIn + (gLut - gIn) * strength) * 255f).roundToInt().coerceIn(0, 255)
            val bOut = ((bIn + (bLut - bIn) * strength) * 255f).roundToInt().coerceIn(0, 255)

            pixels[i] = Color.argb(a, rOut, gOut, bOut)
        }

        val output = Bitmap.createBitmap(width, height, source.config ?: Bitmap.Config.ARGB_8888)
        output.setPixels(pixels, 0, width, 0, 0, width, height)
        return max(1, width).let { output }
    }

    fun resolvePresetForClip(clip: Clip): FilterPreset {
        val label = clip.label.lowercase()
        return when {
            "mono" in label || "noir" in label -> FilterPreset.HIGH_CONTRAST_MONO
            "sunset" in label -> FilterPreset.WARM_SUNSET
            "cyber" in label -> FilterPreset.COOL_CYBER
            "matte" in label -> FilterPreset.MATTE_CINEMA
            "golden" in label -> FilterPreset.GOLDEN_HOUR
            "vivid" in label -> FilterPreset.VIVID_POP
            else -> FilterPreset.NONE
        }
    }
}
