package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class ProjectDraftSummary(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Draft",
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

data class StudioSettings(
    val autoSaveEnabled: Boolean = true,
    val watermarkEnabled: Boolean = true,
    val watermarkText: String = "DJ GYAN SINGH • VIDEO MASTER AI",
    val defaultResolution: ExportResolution = ExportResolution.FHD_1080,
    val defaultFps: ExportFps = ExportFps.FPS_30,
    val defaultBitrate: ExportBitrate = ExportBitrate.HIGH
)

data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val isSticker: Boolean = false,
    val isSubtitle: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.8f,
    val scale: Float = 1f
)

data class PipLayerItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri = Uri.EMPTY,
    val uriString: String = "",
    val title: String = "PIP Layer",
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 0.35f,
    val opacity: Float = 1f,
    val rotationDeg: Float = 0f
)

data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Audio Track",
    val uri: Uri = Uri.EMPTY,
    val uriString: String = "",
    val type: String = "audio",
    val startTimeMs: Long = 0L,
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,
    val beatMarkersMs: List<Long> = emptyList(),
    val noiseReduction: Boolean = false
)

data class ClipKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long = 0L,
    val positionFraction: Float = 0f,
    val zoom: Float = 1f,
    val rotationDeg: Float = 0f,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotation: Float = 0f,
    val opacity: Float = 1f
)

enum class ExportFps {
    FPS_24,
    FPS_30,
    FPS_60
}

enum class ExportBitrate {
    LOW,
    MEDIUM,
    HIGH,
    ULTRA
}

enum class CanvasAspectRatio {
    RATIO_9_16,
    RATIO_16_9,
    RATIO_1_1,
    RATIO_4_5
}

enum class CanvasBackgroundType {
    BLACK,
    WHITE,
    BLUR,
    TRANSPARENT
}

enum class ClipTransitionType {
    NONE,
    FADE,
    DISSOLVE,
    WIPE,
    SLIDE,
    ZOOM,
    SPIN
}
enum class SpeedCurvePreset(val points: List<Float>) {
    NORMAL(listOf(1f, 1f, 1f)),
    MONTAGE(listOf(1f, 2f, 1f)),
    BULLET(listOf(0.5f, 3f, 0.5f)),
    JUMP_CUT(listOf(1f, 3.5f, 1f)),
    SLOW_MOTION(listOf(0.5f, 0.5f, 0.5f)),
    FAST(listOf(2f, 2f, 2f)),
    CUSTOM(listOf(1f, 1f, 1f))
}
