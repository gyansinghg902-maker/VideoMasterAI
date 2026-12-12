package com.djgyansingh.videomasterai.engine

data class ExportQualityConfig(
    val resolutionLabel: String = "1080p Full HD",
    val fps: Int = 30,
    val width: Int = 1080,
    val height: Int = 1920,
    val videoBitrate: Int = 8_000_000
) {
    companion object {
        fun fromSelection(resolutionLabel: String, fps: Int, isLandscape: Boolean = false): ExportQualityConfig {
            val is720p = resolutionLabel.contains("720", ignoreCase = true)
            val shortSide = if (is720p) 720 else 1080
            val longSide = if (is720p) 1280 else 1920

            val (w, h) = if (isLandscape) {
                longSide to shortSide
            } else {
                shortSide to longSide
            }

            val bitrate = when {
                !is720p && fps >= 60 -> 14_000_000
                !is720p -> 8_000_000
                fps >= 60 -> 7_500_000
                else -> 4_500_000
            }

            return ExportQualityConfig(
                resolutionLabel = resolutionLabel,
                fps = fps,
                width = w,
                height = h,
                videoBitrate = bitrate
            )
        }
    }
}
