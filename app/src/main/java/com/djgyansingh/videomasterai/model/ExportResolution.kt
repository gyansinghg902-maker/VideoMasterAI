
package com.djgyansingh.videomasterai.model

object ExportResolutionHelper {

    fun fromLabel(label: String): ExportResolution {
        return ExportResolution.entries.firstOrNull {
            it.label.equals(label, ignoreCase = true) ||
                it.name.equals(label, ignoreCase = true)
        } ?: ExportResolution.FHD_1080
    }

    fun fromSize(width: Int, height: Int): ExportResolution {
        val maxDimension = maxOf(width, height)

        return when {
            maxDimension >= 3840 -> ExportResolution.UHD_4K
            maxDimension >= 1920 -> ExportResolution.FHD_1080
            else -> ExportResolution.HD_720
        }
    }
}
