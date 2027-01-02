
package com.djgyansingh.videomasterai.model

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.FHD_1080,
    val fps: Int = 30,
    val videoBitrateMbps: Int = 20,
    val audioBitrateKbps: Int = 320,
    val outputFileName: String = "VideoMasterAI_Export",
    val saveToGallery: Boolean = true,
    val includeAudio: Boolean = true,
    val includeWatermark: Boolean = false,
    val watermarkText: String = "DJ GYAN",
    val aspectRatio: CanvasAspectRatio = CanvasAspectRatio.RATIO_9_16
)
