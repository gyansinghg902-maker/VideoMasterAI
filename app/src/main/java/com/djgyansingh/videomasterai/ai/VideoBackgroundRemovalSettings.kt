package com.djgyansingh.videomasterai.ai

import android.graphics.Color

/**
 * User-configurable options for the Background Remover export workflow.
 *
 * This is a plain settings model. A screen or ViewModel should persist and
 * update it, then pass the values to VideoBackgroundRemovalExportPipeline.
 */
data class VideoBackgroundRemovalSettings(
    val outputWidth: Int = 1920,
    val outputHeight: Int = 1080,
    val frameIntervalMs: Long = 100L,
    val videoBitRate: Int = 8_000_000,
    val backgroundColor: Int = Color.BLACK,
    val preserveOriginalAudio: Boolean = true
) {
    init {
        require(outputWidth in 2..7680) {
            "Output width must be between 2 and 7680 pixels."
        }
        require(outputHeight in 2..4320) {
            "Output height must be between 2 and 4320 pixels."
        }
        require(outputWidth % 2 == 0 && outputHeight % 2 == 0) {
            "H.264 output width and height must be even numbers."
        }
        require(frameIntervalMs in 17L..1000L) {
            "Frame interval must be between 17 and 1000 milliseconds."
        }
        require(videoBitRate in 500_000..50_000_000) {
            "Video bitrate must be between 500 Kbps and 50 Mbps."
        }
    }

    /** Approximate frame rate derived from the selected frame interval. */
    val frameRate: Int
        get() = (1000.0 / frameIntervalMs.toDouble())
            .toInt()
            .coerceIn(1, 60)

    /** Estimated video bitrate in megabits per second. */
    val bitRateMbps: Float
        get() = videoBitRate / 1_000_000f

    fun validateForExport() {
        // Re-run invariants at the point where settings are consumed.
        require(outputWidth % 2 == 0 && outputHeight % 2 == 0)
        require(frameIntervalMs in 17L..1000L)
        require(videoBitRate in 500_000..50_000_000)
    }

    companion object {
        val SD_480P = VideoBackgroundRemovalSettings(
            outputWidth = 854,
            outputHeight = 480,
            frameIntervalMs = 100L,
            videoBitRate = 2_500_000
        )

        val HD_720P = VideoBackgroundRemovalSettings(
            outputWidth = 1280,
            outputHeight = 720,
            frameIntervalMs = 100L,
            videoBitRate = 5_000_000
        )

        val FULL_HD_1080P = VideoBackgroundRemovalSettings(
            outputWidth = 1920,
            outputHeight = 1080,
            frameIntervalMs = 100L,
            videoBitRate = 8_000_000
        )

        val UHD_4K = VideoBackgroundRemovalSettings(
            outputWidth = 3840,
            outputHeight = 2160,
            frameIntervalMs = 100L,
            videoBitRate = 20_000_000
        )
    }
}
￼Enter
