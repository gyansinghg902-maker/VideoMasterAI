package com.djgyansingh.videomasterai.model

import android.net.Uri

enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    SD_480("480p", 854, 480),
    HD_720("720p", 1280, 720),
    FHD_1080("1080p", 1920, 1080),
    QHD_1440("1440p", 2560, 1440),
    UHD_4K("4K", 3840, 2160),
    ORIGINAL("Original", 0, 0)
}

enum class ExportFps(val fps: Int) {
    FPS_24(24),
    FPS_30(30),
    FPS_60(60)
}

enum class ExportBitrate(val label: String, val bps: Int) {
    LOW("Low", 4_000_000),
    MEDIUM("Medium", 10_000_000),
    HIGH("High", 20_000_000)
}

enum class SpeedCurvePreset(val points: List<Float>) {
    NORMAL(listOf(1f, 1f)),
    HERO(listOf(0.5f, 1.8f, 0.7f)),
    BULLET(listOf(2.5f, 0.4f, 2.2f)),
    JUMP_CUT(listOf(1f, 2.0f, 1f)),
    MONTAGE(listOf(1.5f, 1.2f, 1.8f)),
    FLASH_IN(listOf(2.2f, 1f)),
    FLASH_OUT(listOf(1f, 2.2f))
}

enum class TransitionType { NONE, FADE, DISSOLVE, WIPE, SLIDE }

enum class CanvasAspectRatio(val label: String) {
    RATIO_9_16("9:16"),
    RATIO_16_9("16:9"),
    RATIO_1_1("1:1"),
    RATIO_4_5("4:5")
}

enum class CanvasBackgroundType { BLACK, SOLID, BLUR, GRADIENT }

data class ClipKeyframe(
    val id: String = "",
    val positionFraction: Float = 0f,
    val zoom: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

data class VideoClipItem(
    val id: String = "",
    val uri: Uri = Uri.EMPTY,
    val uriString: String = "",
    val title: String = "",
    val sourceDurationMs: Long = 10_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10_000L,
    val speed: Float = 1f,
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    val curvePoints: List<Float> = SpeedCurvePreset.NORMAL.points,
    val reverse: Boolean = false,
    val isFrozenFrame: Boolean = false,
    val volume: Float = 1f,
    val rotationDeg: Int = 0,
    val flipHorizontal: Boolean = false,
    val cropZoom: Float = 1f,
    val filter: String = "original",
    val exposure: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val fx: String = "none",
    val transition: TransitionType = TransitionType.NONE,
    val transitionDurationMs: Long = 600L,
    val chromaKeyEnabled: Boolean = false,
    val autoBgMatte: Boolean = false,
    val keyframes: List<ClipKeyframe> = emptyList()
)

typealias TimelineClip = VideoClipItem

data class PipLayerItem(
    val id: String = "",
    val uri: Uri = Uri.EMPTY,
    val uriString: String = "",
    val title: String = "",
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 0.4f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

data class AudioTrackItem(
    val id: String = "",
    val title: String = "",
    val uri: Uri? = null,
    val uriString: String? = null,
    val type: String = "music",
    val volume: Float = 1f,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,
    val noiseReduction: Boolean = false,
    val beatMarkersMs: List<Long> = emptyList()
)

data class TextOverlayItem(
    val id: String = "",
    val text: String = "",
    val isSticker: Boolean = false,
    val isSubtitle: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.8f,
    val scale: Float = 1f
)

data class StudioSettings(
    val autoSaveEnabled: Boolean = true,
    val watermarkEnabled: Boolean = true,
    val watermarkText: String = "DJ GYAN SINGH • VIDEO MASTER AI",
    val defaultResolution: ExportResolution = ExportResolution.FHD_1080,
    val defaultFps: ExportFps = ExportFps.FPS_30,
    val defaultBitrate: ExportBitrate = ExportBitrate.HIGH
)

data class ProjectDraftSummary(
    val id: String = "",
    val name: String = "",
    val updatedAt: String = "",
    val clipCount: Int = 0,
    val aspectRatio: CanvasAspectRatio = CanvasAspectRatio.RATIO_9_16,
    val canvasBackground: CanvasBackgroundType = CanvasBackgroundType.BLACK,
    val settings: StudioSettings = StudioSettings(),
    val clipUris: List<String> = emptyList(),
    val pipUris: List<String> = emptyList(),
    val audioUris: List<String> = emptyList(),
    val clipsSnapshot: List<VideoClipItem> = emptyList(),
    val pipSnapshot: List<PipLayerItem> = emptyList(),
    val audioSnapshot: List<AudioTrackItem> = emptyList(),
    val overlaysSnapshot: List<TextOverlayItem> = emptyList()
)
