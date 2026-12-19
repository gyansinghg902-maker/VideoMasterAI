
package com.djgyansingh.videomasterai.model

data class TimelineTrack(
    val id: String,
    val layerType: LayerType,
    val index: Int,
    val title: String,
    val clips: List<Clip> = emptyList()
)

data class TimelineState(
    val tracks: List<TimelineTrack> = emptyList(),
    val totalDurationMs: Long = 0L
)
