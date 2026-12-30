package com.djgyansingh.videomasterai.ai

import android.graphics.Color
import android.net.Uri

/** Background-removal export options shared by the screen and export pipeline. */
data class VideoBackgroundRemovalExportSettings(
    val backgroundMode: BackgroundMode = BackgroundMode.SOLID_COLOR,
    val backgroundColor: Int = Color.BLACK,
    val backgroundImageUri: Uri? = null,
    val confidenceThreshold: Float = 0.55f,
    val frameIntervalMs: Long = 100L,
    val outputWidth: Int? = null,
    val outputHeight: Int? = null,
    val outputFrameRate: Int = 30
) {
    enum class BackgroundMode {
        TRANSPARENT_PNG_FRAMES,
        SOLID_COLOR,
        IMAGE
    }

    init {
        require(confidenceThreshold in 0f..1f) {
            "Confidence threshold must be between 0 and 1."
        }
        require(frameIntervalMs >= 33L) {
            "Frame interval must be at least 33 ms."
        }
        require(outputFrameRate in 1..60) {
            "Output frame rate must be between 1 and 60 fps."
        }
        require((outputWidth == null) == (outputHeight == null)) {
            "Output width and height must either both be set or both be null."
        }
        if (outputWidth != null && outputHeight != null) {
            require(outputWidth > 0 && outputHeight > 0) {
                "Output dimensions must be positive."
            }
            require(outputWidth % 2 == 0 && outputHeight % 2 == 0) {
                "H.264 video output dimensions must be even numbers."
            }
        }
        require(backgroundMode != BackgroundMode.IMAGE || backgroundImageUri != null) {
            "Select a background image when IMAGE mode is selected."
        }
    }

    /** Suggested output size; source dimensions are used when no size is selected. */
    fun resolveOutputSize(sourceWidth: Int, sourceHeight: Int): Pair<Int, Int> {
        require(sourceWidth > 0 && sourceHeight > 0) { "Invalid source dimensions." }
        val width = outputWidth ?: sourceWidth
        val height = outputHeight ?: sourceHeight
        return width to height
    }
}
