
package com.djgyansingh.videomasterai.model

enum class ExportResolution(
    val label: String,
    val width: Int,
    val height: Int,
    val bitrate: Int
) {
    RES_720P("720p HD", 1280, 720, 5_000_000),
    RES_1080P("1080p Full HD", 1920, 1080, 10_000_000),
    RES_4K("4K Ultra HD", 3840, 2160, 35_000_000),
    SD_480("480p SD", 480, 854, 2_000_000),
    HD_720("720p HD Portrait", 720, 1280, 5_000_000),
    FHD_1080("1080p Full HD Portrait", 1080, 1920, 10_000_000),
    FHD_1080P("1080p Full HD", 1920, 1080, 10_000_000),
    QHD_1440("2K QHD Portrait", 1440, 2560, 20_000_000),
    UHD_4K("4K UHD Portrait", 2160, 3840, 35_000_000)
}

enum class ExportFrameRate(val fps: Int, val label: String) {
    FPS_24(24, "24 FPS"),
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS")
}

enum class ExportAspectPreset(
    val label: String,
    val widthRatio: Int,
    val heightRatio: Int
) {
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
    ULTRA,
    HIGH,
    BALANCED,
    COMPACT
}

data class ExportConfig(
    val resolution: ExportResolution = ExportResolution.RES_4K,
    val frameRate: ExportFrameRate = ExportFrameRate.FPS_60,
    val aspectPreset: ExportAspectPreset = ExportAspectPreset.ORIGINAL,
    val videoBitrateMbps: Int = resolution.bitrate / 1_000_000,
    val audioBitrateKbps: Int = 320,
    val outputFileName: String = "VideoMasterAI_Export",
    val removeWatermark: Boolean = true,
    val saveToGallery: Boolean = true,
    val preset: ExportPreset = ExportPreset.CUSTOM,
    val fps: Int = frameRate.fps,
    val bitrateMbps: Int = videoBitrateMbps,
    val containerMimeType: String = "video/mp4",
    val includeAudio: Boolean = true,

    // Video effects
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val filterPreset: String = "Original"
) {
    init {
        require(videoBitrateMbps in 1..50) {
            "Video bitrate must be between 1 and 50 Mbps."
        }

        require(audioBitrateKbps in 64..512) {
            "Audio bitrate must be between 64 and 512 Kbps."
        }

        require(frameRate in ExportFrameRate.entries) {
            "Invalid frame rate."
        }

        require(fps == frameRate.fps) {
            "FPS and frameRate settings must match."
        }

        require(brightness in -1f..1f) {
            "Brightness must be between -1 and 1."
        }

        require(contrast in -1f..1f) {
            "Contrast must be between -1 and 1."
        }

        require(saturation in -100f..100f) {
            "Saturation must be between -100 and 100."
        }

        require(outputFileName.isNotBlank()) {
            "Output file name cannot be empty."
        }

        require(containerMimeType == "video/mp4") {
            "Only MP4 export is currently supported."
        }
    }
}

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
