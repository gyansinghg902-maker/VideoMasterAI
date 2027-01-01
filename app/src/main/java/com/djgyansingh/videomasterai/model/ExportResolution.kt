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
        val isPortrait = height >= width

        return when {
            maxDimension >= 3840 ->
                if (isPortrait) ExportResolution.UHD_4K
                else ExportResolution.RES_4K

            maxDimension >= 2560 ->
                ExportResolution.QHD_1440

            maxDimension >= 1920 ->
                if (isPortrait) ExportResolution.FHD_1080
                else ExportResolution.RES_1080P

            maxDimension >= 1280 ->
                if (isPortrait) ExportResolution.HD_720
                else ExportResolution.RES_720P

            else -> ExportResolution.SD_480
        }
    }
}
