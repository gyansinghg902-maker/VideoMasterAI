package com.djgyansingh.videomasterai.ai

import android.graphics.Color

data class VideoBackgroundRemovalSettings(
    val outputWidth: Int = 1920,
    val outputHeight: Int = 1080,
    val frameIntervalMs: Long = 100L,
    val videoBitRate: Int = 8_000_000,
    val backgroundColor: Int = Color.BLACK,
    val preserveOriginalAudio: Boolean = true
) {
    init {
        require(outputWidth in 2..7680)
        require(outputHeight in 2..4320)
        require(outputWidth % 2 == 0 && outputHeight % 2 == 0)
        require(frameIntervalMs in 17L..1000L)
        require(videoBitRate in 500_000..50_000_000)
    }

    val frameRate: Int
        get() = (1000.0 / frameIntervalMs.toDouble())
            .toInt()
            .coerceIn(1, 60)

    val bitRateMbps: Float
        get() = videoBitRate / 1_000_000f

    fun validateForExport() {
        require(outputWidth % 2 == 0 && outputHeight % 2 == 0)
        require(frameIntervalMs in 17L..1000L)
        require(videoBitRate in 500_000..50_000_000)
    }

    companion object {
        val SD_480P = VideoBackgroundRemovalSettings(
            outputWidth = 854,
            outputHeight = 480,
            videoBitRate = 2_500_000
        )

        val HD_720P = VideoBackgroundRemovalSettings(
            outputWidth = 1280,
            outputHeight = 720,
            videoBitRate = 5_000_000
        )

        val FULL_HD_1080P = VideoBackgroundRemovalSettings(
            outputWidth = 1920,
            outputHeight = 1080,
            videoBitRate = 8_000_000
        )

        val UHD_4K = VideoBackgroundRemovalSettings(
            outputWidth = 3840,
            outputHeight = 2160,
            videoBitRate = 20_000_000
        )
    }
}
