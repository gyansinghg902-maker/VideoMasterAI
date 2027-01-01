
package com.djgyansingh.videomasterai.model

/**
 * Export resolution helper.
 *
 * ExportResolution enum is declared only in ExportModels.kt.
 * This file must not declare another ExportResolution enum.
 */
object ExportResolutionHelper {

    fun fromLabel(label: String): ExportResolution {
        val normalized = label.trim()

        return ExportResolution.entries.firstOrNull { resolution ->
            resolution.label.equals(normalized, ignoreCase = true) ||
                resolution.name.equals(normalized, ignoreCase = true)
        } ?: ExportResolution.FHD_1080
    }

    fun fromSize(
        width: Int,
        height: Int
    ): ExportResolution {

        if (width <= 0 || height <= 0) {
            return ExportResolution.FHD_1080
        }

        val isLandscape = width >= height
        val longestSide = maxOf(width, height)

        return when {
            longestSide >= 3840 -> {
                if (isLandscape) {
                    ExportResolution.RES_4K
                } else {
                    ExportResolution.UHD_4K
                }
            }

            longestSide >= 1920 -> {
                if (isLandscape) {
                    ExportResolution.RES_1080P
                } else {
                    ExportResolution.FHD_1080
                }
            }

            else -> {
                if (isLandscape) {
                    ExportResolution.RES_720P
                } else {
                    ExportResolution.HD_720
                }
            }
        }
    }

    fun getSupportedResolutions(): List<ExportResolution> {
        return ExportResolution.entries.toList()
    }

    fun getDefaultResolution(): ExportResolution {
        return ExportResolution.FHD_1080
    }
}
