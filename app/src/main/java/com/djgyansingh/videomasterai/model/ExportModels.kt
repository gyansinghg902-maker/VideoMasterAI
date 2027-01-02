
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

    SD_480("480p SD Portrait", 480, 854, 2_000_000),
    HD_720("720p HD Portrait", 720, 1280, 5_000_000),
    FHD_1080("1080p Full HD Portrait", 1080, 1920, 10_000_000),
    QHD_1440("2K QHD Portrait", 1440, 2560, 20_000_000),
    UHD_4K("4K UHD Portrait", 2160, 3840, 35_000_000)
}

enum class ExportFrameRate(
    val fps: Int,
    val label: String
) {
    FPS_24(24, "24 FPS"),
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS");

    companion object {
        fun fromFps(fps: Int): ExportFrameRate =
            entries.firstOrNull { it.fps == fps } ?: FPS_30
    }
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

enum class ExportStatus {
    IDLE,
    EXPORTING,
    COMPLETED,
    FAILED,
    CANCELLED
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

    // Backward compatibility
    val fps: Int = frameRate.fps,
    val bitrateMbps: Int = videoBitrateMbps,

    val containerMimeType: String = "video/mp4",
    val includeAudio: Boolean = true,

    // Video settings
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
    val filterPreset: String = "Original",

    // Audio settings
    val masterVolume: Float = 1f,
    val audioFadeInMs: Long = 0L,
    val audioFadeOutMs: Long = 0L,
    val noiseReductionEnabled: Boolean = false,
    val noiseReductionStrength: Float = 0.5f,

    // Additional video settings
    val preserveOriginalAudio: Boolean = true,
    val maintainAspectRatio: Boolean = true,
    val rotationDegrees: Float = 0f,
    val allowFrameDrop: Boolean = true,
    val exportQuality: ExportQuality = ExportQuality.HIGH
) {
    val effectiveFrameRate: ExportFrameRate
        get() = ExportFrameRate.fromFps(fps)

    val effectiveVideoBitrateMbps: Int
        get() = videoBitrateMbps

    val videoBitrateBps: Int
        get() = (videoBitrateMbps.toLong() * 1_000_000L)
            .coerceIn(1_000_000L, 50_000_000L)
            .toInt()

    val audioBitrateBps: Int
        get() = audioBitrateKbps * 1_000

    init {
        require(videoBitrateMbps in 1..100) {
            "Video bitrate must be between 1 and 100 Mbps."
        }

        require(bitrateMbps in 1..100) {
            "Bitrate must be between 1 and 100 Mbps."
        }

        require(audioBitrateKbps in 64..512) {
            "Audio bitrate must be between 64 and 512 Kbps."
        }

        require(fps == 24 || fps == 30 || fps == 60) {
            "Supported FPS values are 24, 30 and 60."
        }

        require(frameRate.fps in 24..60) {
            "Invalid frame rate."
        }

        require(brightness.isFinite() && brightness in -1f..1f)
        require(contrast.isFinite() && contrast in -1f..1f)
        require(saturation.isFinite() && saturation in -100f..100f)

        require(masterVolume.isFinite() && masterVolume in 0f..2f)

        require(audioFadeInMs >= 0L)
        require(audioFadeOutMs >= 0L)

        require(
            noiseReductionStrength.isFinite() &&
            noiseReductionStrength in 0f..1f
        )

        require(rotationDegrees.isFinite())
        require(outputFileName.isNotBlank())
        require(containerMimeType == "video/mp4")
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
