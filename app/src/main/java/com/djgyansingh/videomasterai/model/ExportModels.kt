package com.djgyansingh.videomasterai.model

enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    RES_720P("720p HD", 1280, 720),
    RES_1080P("1080p Full HD", 1920, 1080),
    RES_4K("4K Ultra HD", 3840, 2160)
}

enum class ExportFrameRate(val fps: Int, val label: String) {
    FPS_24(24, "24 FPS"),
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS")
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.RES_4K,
    val frameRate: ExportFrameRate = ExportFrameRate.FPS_60,
    val videoBitrateMbps: Int = 50,
    val audioBitrateKbps: Int = 320,
    val outputFileName: String = "VideoMasterAI_Export",
    val removeWatermark: Boolean = true
)

sealed interface ExportProgressState {
    data object Idle : ExportProgressState
    data class InProgress(
        val progressPercent: Int,
        val statusMessage: String,
        val estimatedSecondsRemaining: Long? = null
    ) : ExportProgressState
    data class Completed(
        val outputPath: String,
        val durationMs: Long
    ) : ExportProgressState
    data class Failed(
        val errorMessage: String
    ) : ExportProgressState
    data object Cancelled : ExportProgressState
}
