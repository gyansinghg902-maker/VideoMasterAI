
package com.djgyansingh.videomasterai.model

import android.net.Uri

enum class ExportResolution(val label: String, val width: Int, val height: Int) {
    SD_480("480p", 854, 480),
    HD_720("720p", 1280, 720),
    FULL_HD_1080("1080p", 1920, 1080),
    UHD_4K("4K", 3840, 2160)
}

enum class ExportFps(val fps: Int) {
    FPS_24(24),
    FPS_30(30),
    FPS_60(60)
}

data class TimelineClip(
    val id: String,
    val title: String,
    val uri: Uri,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val muted: Boolean = false,
    val speed: Float = 1f,
    val speedCurve: String = "normal",
    val reverse: Boolean = false,
    val cropZoom: Float = 1f,
    val exposure: Float = 0f,
    val saturation: Float = 0f,
    val warmth: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val filter: String = "original",
    val fx: String = "",
    val transition: String = "",
    val chromaKeyEnabled: Boolean = false,
    val rotationDeg: Int = 0,
    val flipHorizontal: Boolean = false,
    val keyframes: List<ClipKeyframe> = emptyList()
) {
    val activeDurationMs: Long
        get() = ((trimEndMs - trimStartMs).coerceAtLeast(0L) / speed.coerceAtLeast(0.01f)).toLong()
}

data class ClipKeyframe(
    val speed: Float = 1f,
    val rotationDeg: Float = 0f,
    val zoom: Float = 1f
)

data class PipLayer(
    val id: String,
    val title: String,
    val uri: Uri? = null,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 0.5f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

data class AudioTrack(
    val id: String,
    val title: String,
    val uri: Uri? = null,
    val type: String = "music",
    val volume: Float = 1f,
    val noiseReduction: Boolean = false
)

data class TextOverlay(
    val id: String,
    val text: String,
    val isSticker: Boolean = false,
    val isSubtitle: Boolean = false,
    val x: Float = 0.5f,
    val y: Float = 0.5f
)
