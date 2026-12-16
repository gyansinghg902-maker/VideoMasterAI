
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

enum class ExportAspectPreset(val label: String, val widthRatio: Int, val heightRatio: Int) {
    ORIGINAL("Original", 0, 0),
    REELS_9_16("Reels / Shorts (9:16)", 9, 16),
    YOUTUBE_16_9("YouTube (16:9)", 16, 9),
    SQUARE_1_1("Square (1:1)", 1, 1)
}

enum class ExportPreset {
    REELS_1080P_60,
    YOUTUBE_4K_60,
    WHATSAPP_FAST_720P,
    CUSTOM
}

enum class ExportQuality {
    ULTRA, HIGH, BALANCED, COMPACT
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.RES_4K,
    val frameRate: ExportFrameRate = ExportFrameRate.FPS_60,
    val aspectPreset: ExportAspectPreset = ExportAspectPreset.ORIGINAL,
    val videoBitrateMbps: Int = 50,
    val audioBitrateKbps: Int = 320,
    val outputFileName: String = "VideoMasterAI_Export",
    val removeWatermark: Boolean = true,
    val saveToGallery: Boolean = true,

    val preset: ExportPreset = ExportPreset.CUSTOM,
    val fps: Int = frameRate.fps,
    val bitrateMbps: Int = videoBitrateMbps,
    val containerMimeType: String = "video/mp4",
    val includeAudio: Boolean = true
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

    data class Failed(val errorMessage: String) : ExportProgressState

    data object Cancelled : ExportProgressState
}
