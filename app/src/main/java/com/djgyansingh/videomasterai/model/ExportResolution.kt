
package com.djgyansingh.videomasterai.model

enum class ExportResolution(
    val width: Int,
    val height: Int,
    val label: String,
    val bitrate: Int
) {
    SD_480(
        width = 480,
        height = 854,
        label = "480p SD",
        bitrate = 2_000_000
    ),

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
        bitrate = 10_000_000
    ),

    QHD_1440(
        width = 1440,
        height = 2560,
        label = "2K QHD",
        bitrate = 20_000_000
    ),

    UHD_4K(
        width = 2160,
        height = 3840,
        label = "4K UHD",
        bitrate = 35_000_000
    )
}
