package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class LayerType {
    VIDEO,
    AUDIO,
    TEXT,
    PIP
}

enum class MediaSourceType {
    VIDEO,
    IMAGE,
    AUDIO,
    GENERATED_AI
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
    val textColorArgb: Long = 0xFFFFFFFF,
    val backgroundColorArgb: Long? = null,
    val isBold: Boolean = false,
    val isItalic: Boolean = false
)

data class Clip(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String,
    val layerType: LayerType,
    val sourceType: MediaSourceType,
    val sourceUri: String,
    val label: String = "",
    val startTimeMs: Long,
    val durationMs: Long,
    val sourceStartOffsetMs: Long = 0L,
    val sourceEndOffsetMs: Long? = null,
    val isReversed: Boolean = false,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val cropRect: CropRect = CropRect(),
    val textStyle: TextOverlayStyle? = null,
    val speedCurveType: SpeedCurveType = SpeedCurveType.NORMAL,
    val customSpeedFactor: Float = 1f,
    val colorGrading: ColorGradingParams = ColorGradingParams(),
    val effectId: String? = null,
    val stickerId: String? = null,
    val incomingTransition: TransitionConfig? = null,
    val outgoingTransition: TransitionConfig? = null,
    val keyframes: List<Keyframe> = emptyList()
) {
    val endTimeMs: Long
        get() = startTimeMs + durationMs
}

data class TimelineTrack(
    val id: String = UUID.randomUUID().toString(),
    val layerType: LayerType,
    val index: Int,
    val title: String,
    val isLocked: Boolean = false,
    val isVisible: Boolean = true,
    val isMuted: Boolean = false,
    val clips: List<Clip> = emptyList()
)

data class TimelineState(
    val tracks: List<TimelineTrack> = emptyList(),
    val playheadPositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val zoomLevel: Float = 1f,
    val selectedClipId: String? = null,
    val selectedTrackId: String? = null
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
