
package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class LayerType {
    VIDEO,
    AUDIO,
    IMAGE,
    TEXT,
    STICKER,
    OVERLAY,
    PIP
}

data class Clip(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String = "",
    val layerType: LayerType = LayerType.VIDEO,
    val sourceType: MediaSourceType = MediaSourceType.LOCAL,
    val sourceUri: String = "",
    val label: String = "Clip",
    val startTimeMs: Long = 0L,
    val durationMs: Long = 0L,
    val sourceStartOffsetMs: Long = 0L,
    val sourceEndOffsetMs: Long = durationMs,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false
) {
    val endTimeMs: Long
        get() = startTimeMs + durationMs.coerceAtLeast(0L)
}

data class TimelineTrack(
    val id: String = UUID.randomUUID().toString(),
    val layerType: LayerType = LayerType.VIDEO,
    val index: Int = 0,
    val title: String = "Track",
    val clips: List<Clip> = emptyList(),
    val isLocked: Boolean = false,
    val isMuted: Boolean = false,
    val isVisible: Boolean = true
)

data class TimelineState(
    val tracks: List<TimelineTrack> = emptyList(),
    val selectedClipId: String? = null,
    val selectedTrackId: String? = null,
    val totalDurationMs: Long = 0L,
    val playheadPositionMs: Long = 0L,
    val zoomLevel: Float = 1f,
    val snapToBeats: Boolean = true,
    val beatMarkers: List<TimelineMarker> = emptyList()
)

data class TimelineMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String = ""
)
