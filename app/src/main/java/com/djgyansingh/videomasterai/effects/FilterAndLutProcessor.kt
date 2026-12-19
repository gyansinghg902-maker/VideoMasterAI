
package com.djgyansingh.videomasterai.effects

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.djgyansingh.videomasterai.model.Clip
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
    val strength: Float = 1f,
    val size: Int = 3,
    val tableRgb: FloatArray = createIdentityLut(3)
) {
    val isValid: Boolean
        get() {
            val safeSize = size.coerceIn(2, 16)
            return size in 2..16 &&
                tableRgb.size == safeSize * safeSize * safeSize * 3 &&
                tableRgb.all { it.isFinite() }
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is LutConfig) return false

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
            val result = FloatArray(total)

            var index = 0

            for (b in 0 until safeSize) {
                val blue = b.toFloat() / (safeSize - 1)

                for (g in 0 until safeSize) {
                    val green = g.toFloat() / (safeSize - 1)

                    for (r in 0 until safeSize) {
                        val red = r.toFloat() / (safeSize - 1)

                        result[index++] = red
                        result[index++] = green
                        result[index++] = blue
                    }
                }
            }

            return result
        }
    }
}

class FilterAndLutProcessor {

    fun buildFilterMatrix(
        preset: FilterPreset,
        intensity: Float = 1f
    ): ColorMatrix {

        val k = if (intensity.isFinite()) {
            intensity.coerceIn(0f, 1f)
        } else {
            1f
        }

        val baseMatrix = when (preset) {

            FilterPreset.NONE -> ColorMatrix()

            FilterPreset.VIVID_POP -> ColorMatrix(
                floatArrayOf(
                    1.22f, -0.04f, 0f, 0f, 6f,
                    -0.03f, 1.24f, -0.02f, 0f, 6f,
                    -0.02f, 0f, 1.26f, 0f, 8f,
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
                    0.88f, 0f, 0.12f, 0f, -4f,
                    0f, 1.04f, 0.08f, 0f, 2f,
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
                val gray = ColorMatrix().apply {
                    setSaturation(0f)
                }

                val contrast = 1.45f
                val offset = (-0.5f * contrast + 0.5f) * 255f

                val contrastMatrix = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, offset,
                        0f, contrast, 0f, 0f, offset,
                        0f, 0f, contrast, 0f, offset,
                        0f, 0f, 0f, 1f, 0f
                    )
                )

                gray.postConcat(contrastMatrix)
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
        if (k <= 0f) return ColorMatrix()

        val identity = ColorMatrix().array
        val target = baseMatrix.array

        return ColorMatrix(
            FloatArray(20) { index ->
                identity[index] +
                    (target[index] - identity[index]) * k
            }
        )
    }

    fun createColorFilter(
        preset: FilterPreset,
        intensity: Float = 1f
    ): ColorMatrixColorFilter {
        return ColorMatrixColorFilter(
            buildFilterMatrix(preset, intensity)
        )
    }

    fun applyLutToBitmap(
        source: Bitmap,
        lut: LutConfig
    ): Bitmap {

        if (source.isRecycled) return source

        if (!lut.isValid) {
            return source.copy(
                Bitmap.Config.ARGB_8888,
                false
            ) ?: source
        }

        val strength = if (lut.strength.isFinite()) {
            lut.strength.coerceIn(0f, 1f)
        } else {
            0f
        }

        if (strength <= 0f) {
            return source.copy(
                Bitmap.Config.ARGB_8888,
                false
            ) ?: source
        }

        val width = source.width
        val height = source.height

        val pixels = IntArray(width * height)

        source.getPixels(
            pixels,
            0,
            width,
            0,
            0,
            width,
            height
        )

        val lutSize = lut.size
        val maxIndex = lutSize - 1
        val table = lut.tableRgb

        for (i in pixels.indices) {

            val pixel = pixels[i]

            val alpha = Color.alpha(pixel)
            val red = Color.red(pixel) / 255f
            val green = Color.green(pixel) / 255f
            val blue = Color.blue(pixel) / 255f

            val rIndex = (red * maxIndex)
                .roundToInt()
                .coerceIn(0, maxIndex)

            val gIndex = (green * maxIndex)
                .roundToInt()
                .coerceIn(0, maxIndex)

            val bIndex = (blue * maxIndex)
                .roundToInt()
                .coerceIn(0, maxIndex)

            val offset =
                ((bIndex * lutSize + gIndex) * lutSize + rIndex) * 3

            val lutRed = table[offset].coerceIn(0f, 1f)
            val lutGreen = table[offset + 1].coerceIn(0f, 1f)
            val lutBlue = table[offset + 2].coerceIn(0f, 1f)

            val outputRed = (
                red + (lutRed - red) * strength
                ).times(255f).roundToInt().coerceIn(0, 255)

            val outputGreen = (
                green + (lutGreen - green) * strength
                ).times(255f).roundToInt().coerceIn(0, 255)

            val outputBlue = (
                blue + (lutBlue - blue) * strength
                ).times(255f).roundToInt().coerceIn(0, 255)

            pixels[i] = Color.argb(
                alpha,
                outputRed,
                outputGreen,
                outputBlue
            )
        }

        val output = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )

        output.setPixels(
            pixels,
            0,
            width,
            0,
            0,
            width,
            height
        )

        return output
    }

    fun resolvePresetForClip(
        clip: Clip
    ): FilterPreset {

        val label = clip.label.lowercase()

        return when {
            "mono" in label || "noir" in label ->
                FilterPreset.HIGH_CONTRAST_MONO

            "sunset" in label ->
                FilterPreset.WARM_SUNSET

            "cyber" in label ->
                FilterPreset.COOL_CYBER

            "matte" in label ->
                FilterPreset.MATTE_CINEMA

            "golden" in label ->
                FilterPreset.GOLDEN_HOUR

            "vivid" in label ->
                FilterPreset.VIVID_POP

            else -> FilterPreset.NONE
        }
    }
}
