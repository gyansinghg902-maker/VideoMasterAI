
package com.djgyansingh.videomasterai.model

import java.util.UUID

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
    val beatMarkers: List<BeatMarker> = emptyList(),
    val stickerPlacements: List<StickerPlacement> = emptyList()
)

data class TimelineMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String = ""
)
