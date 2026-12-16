package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class LayerType {
    VIDEO,
    AUDIO,
    TEXT,
    PIP,
    STICKER,
    VOICEOVER,
    SFX
}

enum class MediaSourceType {
    VIDEO,
    IMAGE,
    AUDIO,
    GENERATED_AI,
    FREEZE_FRAME
}

enum class BlendMode {
    NORMAL,
    MULTIPLY,
    SCREEN,
    OVERLAY,
    DARKEN,
    LIGHTEN
}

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

enum class MaskShapeType {
    NONE,
    LINEAR,
    CIRCLE,
    RECTANGLE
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
    val isItalic: Boolean = false,
    val posX: Float = 0f,
    val posY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f
)

data class Keyframe(
    val id: String = UUID.randomUUID().toString(),
    val timeOffsetMs: Long,
    val property: KeyframeProperty = KeyframeProperty.SCALE,
    val value: Float = 1f,
    val easing: EasingType = EasingType.EASE_IN_OUT
)

data class MaskConfig(
    val enabled: Boolean = false,
    val shape: MaskShapeType = MaskShapeType.NONE,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 0.6f,
    val height: Float = 0.6f,
    val rotationDeg: Float = 0f,
    val feather: Float = 0.15f,
    val invert: Boolean = false
)

data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val keyColorArgb: Long = 0xFF00FF00L,
    val similarity: Float = 0.35f,
    val smoothness: Float = 0.12f,
    val spillSuppression: Float = 0.25f
)

data class BeatMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String = "Beat",
    val isManual: Boolean = true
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
    val posX: Float = 0f,
    val posY: Float = 0f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val cropRect: CropRect = CropRect(),
    val maskConfig: MaskConfig = MaskConfig(),
    val chromaKeyConfig: ChromaKeyConfig = ChromaKeyConfig(),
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
    val beatMarkers: List<BeatMarker> = emptyList(),
    val snapToBeats: Boolean = true,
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
