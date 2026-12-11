
package com.djgyansingh.videomasterai.model

enum class ExportResolution(
    val width: Int,
    val height: Int,
    val label: String
) {
    HD_720(
        width = 720,
        height = 1280,
        label = "720p HD"
    ),

    FHD_1080(
        width = 1080,
        height = 1920,
        label = "1080p Full HD"
    )
}
