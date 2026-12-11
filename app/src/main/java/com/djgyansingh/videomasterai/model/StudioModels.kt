package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    HD_720("720p", 1280, 720),
    FHD_1080("1080p", 1920, 1080),
    QHD_2K("2K", 2560, 1440),
    UHD_4K("4K", 3840, 2160)
}

enum class ExportFps(val fps: Int) {
    FPS_24(24),
    FPS_30(30),
    FPS_60(60)
}

enum class ExportBitrate(val label: String, val bps: Int) {
    LOW("Low (6 Mbps)", 6_000_000),
    MEDIUM("Medium (15 Mbps)", 15_000_000),
    HIGH("High (30 Mbps)", 30_000_000),
    ULTRA("Ultra (50 Mbps)", 50_000_000)
}

enum class CanvasAspectRatio(val label: String, val ratio: Float) {
    ORIGINAL("Original", 0f),
    RATIO_9_16("9:16 Reels", 9f / 16f),
    RATIO_16_9("16:9 YouTube", 16f / 9f),
    RATIO_1_1("1:1 Square", 1f),
    RATIO_4_5("4:5 Insta", 4f / 5f),
    RATIO_21_9("21:9 Cinema", 21f / 9f)
}

enum class CanvasBackgroundType(val label: String) {
    BLACK("Solid Black"),
    BLUR("Blur Video BG"),
    PURPLE_GLOW("Royal Purple"),
    GOLD_STUDIO("DJ Gold"),
    WHITE("Pure White")
}

enum class TransitionType(val label: String) {
    NONE("None"),
    DISSOLVE("Dissolve"),
    ZOOM_IN("Zoom In"),
    SLIDE_LEFT("Slide Left"),
    GLITCH("Glitch"),
    PURPLE_FLASH("Flash")
}

enum class SpeedCurvePreset(val label: String, val points: List<Float>) {
    NORMAL("Normal", listOf(1f, 1f, 1f, 1f)),
    CUSTOM("Custom Curve", listOf(1f, 1.4f, 0.8f, 1.2f)),
    MONTAGE("Montage", listOf(0.6f, 2.2f, 0.8f, 1.8f)),
    HERO("Hero", listOf(1.5f, 0.4f, 0.4f, 1.8f)),
    BULLET("Bullet", listOf(2.0f, 0.3f, 2.0f, 1.0f)),
    JUMP_CUT("Jump Cut", listOf(0.8f, 2.5f, 2.5f, 0.7f)),
    FLASH_IN("Flash In", listOf(2.5f, 1.5f, 1.0f, 1.0f))
}

data class StudioSettings(
    val autoSaveEnabled: Boolean = true,
    val watermarkEnabled: Boolean = true,
    val watermarkText: String = "DJ GYAN SINGH • VIDEO MASTER AI",
    val defaultResolution: ExportResolution = ExportResolution.FHD_1080,
    val defaultFps: ExportFps = ExportFps.FPS_30,
    val defaultBitrate: ExportBitrate = ExportBitrate.HIGH
)

data class ClipKeyframe(
    val id: String = UUID.randomUUID().toString(),
    val positionFraction: Float = 0f,
    val zoom: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

data class VideoClipItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val uriString: String = uri.toString(),
    val title: String,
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
) {
    val activeDurationMs: Long
        get() {
            val safeSourceDuration = sourceDurationMs.coerceAtLeast(300L)
            val safeStart = trimStartMs.coerceIn(0L, (safeSourceDuration - 300L).coerceAtLeast(0L))
            val safeEnd = trimEndMs.coerceIn((safeStart + 300L).coerceAtMost(safeSourceDuration), safeSourceDuration)
            val trimmedSpanMs = (safeEnd - safeStart).coerceAtLeast(300L)
            val safeSpeed = if (speed.isFinite() && speed > 0.05f) speed.coerceIn(0.25f, 8.0f) else 1.0f
            return (trimmedSpanMs.toDouble() / safeSpeed.toDouble()).toLong().coerceAtLeast(300L)
        }

    fun speedAtFraction(fraction: Float): Float {
        if (speedCurve == SpeedCurvePreset.NORMAL && curvePoints.all { kotlin.math.abs(it - 1f) < 0.01f }) {
            return speed.coerceIn(0.25f, 3.0f)
        }
        val pts = curvePoints.ifEmpty { speedCurve.points }.map { it.coerceIn(0.25f, 3.0f) }
        if (pts.size == 1) return pts.first()
        val f = fraction.coerceIn(0f, 1f) * (pts.size - 1)
        val idx = f.toInt().coerceIn(0, pts.size - 2)
        val localT = f - idx
        val interpolated = pts[idx] + (pts[idx + 1] - pts[idx]) * localT
        return interpolated.coerceIn(0.25f, 3.0f)
    }
}

data class PipLayerItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val uriString: String = uri.toString(),
    val title: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 0.4f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val uri: Uri?,
    val uriString: String? = uri?.toString(),
    val type: String = "music", // music, sfx, voiceover
    val volume: Float = 1f,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,
    val noiseReduction: Boolean = false,
    val beatMarkersMs: List<Long> = emptyList()
)

data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isSticker: Boolean = false,
    val isSubtitle: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.8f,
    val scale: Float = 1f
)

data class ProjectDraftSummary(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val updatedAt: String,
    val clipCount: Int,
    val aspectRatio: CanvasAspectRatio,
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
