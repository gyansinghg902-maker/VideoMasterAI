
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
        fun fromFps(fps: Int): ExportFrameRate {
            return entries.firstOrNull { it.fps == fps }
                ?: FPS_30
        }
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

data class ExportConfig(

    val resolution: ExportResolution =
        ExportResolution.RES_4K,

    val frameRate: ExportFrameRate =
        ExportFrameRate.FPS_60,

    val aspectPreset: ExportAspectPreset =
        ExportAspectPreset.ORIGINAL,

    val videoBitrateMbps: Int =
        resolution.bitrate / 1_000_000,

    val audioBitrateKbps: Int = 320,

    val outputFileName: String =
        "VideoMasterAI_Export",

    val removeWatermark: Boolean = true,

    val saveToGallery: Boolean = true,

    val preset: ExportPreset =
        ExportPreset.CUSTOM,

    // Backward-compatible FPS field.
    // Media3ExportEngine should use this value.
    val fps: Int = frameRate.fps,

    // Backward-compatible bitrate field.
    val bitrateMbps: Int = videoBitrateMbps,

    val containerMimeType: String = "video/mp4",

    val includeAudio: Boolean = true,

    // VIDEO COLOR SETTINGS

    val brightness: Float = 0f,

    val contrast: Float = 0f,

    val saturation: Float = 0f,

    val filterPreset: String = "Original",

    // AUDIO SETTINGS

    val masterVolume: Float = 1f,

    val audioFadeInMs: Long = 0L,

    val audioFadeOutMs: Long = 0L,

    val noiseReductionEnabled: Boolean = false,

    val noiseReductionStrength: Float = 0.5f,

    // VIDEO SETTINGS

    val preserveOriginalAudio: Boolean = true,

    val maintainAspectRatio: Boolean = true,

    val rotationDegrees: Float = 0f,

    val allowFrameDrop: Boolean = true,

    val exportQuality: ExportQuality =
        ExportQuality.HIGH

) {

    val effectiveFrameRate: ExportFrameRate
        get() = ExportFrameRate.fromFps(fps)

    val effectiveVideoBitrateMbps: Int
        get() = videoBitrateMbps

    val videoBitrateBps: Int
        get() = (effectiveVideoBitrateMbps * 1_000_000)
            .coerceIn(1_000_000, 50_000_000)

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

        require(fps in 24..60) {
            "FPS must be between 24 and 60."
        }

        require(fps == 24 || fps == 30 || fps == 60) {
            "Supported FPS values are 24, 30 and 60."
        }

        require(frameRate.fps in 24..60) {
            "Frame rate must be 24, 30 or 60 FPS."
        }

        require(brightness.isFinite() && brightness in -1f..1f) {
            "Brightness must be between -1 and 1."
        }

        require(contrast.isFinite() && contrast in -1f..1f) {
            "Contrast must be between -1 and 1."
        }

        require(saturation.isFinite() && saturation in -100f..100f) {
            "Saturation must be between -100 and 100."
        }

        require(
            masterVolume.isFinite() &&
                masterVolume in 0f..2f
        ) {
            "Master volume must be between 0 and 2."
        }

        require(audioFadeInMs >= 0L) {
            "Audio fade in cannot be negative."
        }

        require(audioFadeOutMs >= 0L) {
            "Audio fade out cannot be negative."
        }

        require(
            noiseReductionStrength.isFinite() &&
                noiseReductionStrength in 0f..1f
        ) {
            "Noise reduction strength must be between 0 and 1."
        }

        require(rotationDegrees.isFinite()) {
            "Rotation must be a valid number."
        }

        require(outputFileName.isNotBlank()) {
            "Output file name cannot be empty."
        }

        require(containerMimeType == "video/mp4") {
            "Only MP4 export is supported."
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
