
package com.djgyansingh.videomasterai.model

enum class ExportResolution(
    val width: Int,
    val height: Int,
    val label: String,
    val bitrate: Int
) {
    HD_720(
        width = 720,
        height = 1280,
        label = "720p HD",
        bitrate = 5_000_000
    ),

    FHD_1080(
        width = 1080,
        height = 1920,
        label = "1080p Full HD",
        bitrate = 12_000_000
    ),

    UHD_4K(
        width = 2160,
        height = 3840,
        label = "4K Ultra HD",
        bitrate = 35_000_000
    );

    companion object {
        fun fromLabel(label: String): ExportResolution {
            return entries.firstOrNull {
                it.label.equals(label, ignoreCase = true) ||
                    it.name.equals(label, ignoreCase = true)
            } ?: FHD_1080
        }

        fun fromSize(width: Int, height: Int): ExportResolution {
            val maxDimension = maxOf(width, height)

            return when {
                maxDimension >= 3840 -> UHD_4K
                maxDimension >= 1920 -> FHD_1080
                else -> HD_720
            }
        }
    }
}
