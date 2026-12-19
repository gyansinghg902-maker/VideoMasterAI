
package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class EasingType {
    LINEAR,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT
}

enum class KeyframeProperty {
    POS_X,
    POS_Y,
    SCALE,
    ROTATION,
    OPACITY,
    VOLUME
}

data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
)

data class TextOverlayStyle(
    val text: String = "",
    val fontSizeSp: Float = 24f,
    val textColorArgb: Long = 0xFFFFFFFFL,
    val backgroundColorArgb: Long? = null,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

data class BeatMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String = "Beat",
    val isManual: Boolean = true
)

data class VideoProject(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Untitled Project",
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val aspectRatioWidth: Int = 9,
    val aspectRatioHeight: Int = 16,
    val timelineState: TimelineState = TimelineState(),
    val exportConfig: ExportConfig = ExportConfig()
)
