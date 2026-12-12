
package com.djgyansingh.videomasterai.ui

import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.aspectRatio

enum class CanvasRatio(
    val label: String,
    val ratio: Float
) {
    VERTICAL_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f),
    SQUARE_1_1("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f)
}

fun Modifier.applyCanvasRatio(
    ratio: CanvasRatio
): Modifier {
    return this.aspectRatio(ratio.ratio)
}

object CanvasAspectHelper {

    fun getPresets(): List<CanvasRatio> {
        return CanvasRatio.entries
    }

    fun getLabel(ratio: CanvasRatio): String {
        return ratio.label
    }

    fun calculateHeight(
        width: Float,
        ratio: CanvasRatio
    ): Float {
        return width / ratio.ratio
    }

    fun calculateWidth(
        height: Float,
        ratio: CanvasRatio
    ): Float {
        return height * ratio.ratio
    }
}
