package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.LayerType
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.TimelineTrack

class TimelineController {

    fun ensureDefaultTracks(state: TimelineState): TimelineState {
        if (state.tracks.isNotEmpty()) return recalculateDuration(state)
        val defaultTracks = listOf(
            TimelineTrack(layerType = LayerType.VIDEO, index = 0, title = "Main Video"),
            TimelineTrack(layerType = LayerType.PIP, index = 1, title = "PIP / Overlay"),
            TimelineTrack(layerType = LayerType.TEXT, index = 2, title = "Text & Captions"),
            TimelineTrack(layerType = LayerType.AUDIO, index = 3, title = "Audio & Voiceover")
        )
        return recalculateDuration(state.copy(tracks = defaultTracks))
    }

    fun selectClip(state: TimelineState, clipId: String?): TimelineState {
        val trackId = clipId?.let { id ->
            state.tracks.firstOrNull { track -> track.clips.any { it.id == id } }?.id
        }
        return state.copy(
            selectedClipId = clipId,
            selectedTrackId = trackId ?: state.selectedTrackId
        )
    }

    fun selectTrack(state: TimelineState, trackId: String?): TimelineState {
        return state.copy(selectedTrackId = trackId)
    }

    fun seekTo(state: TimelineState, positionMs: Long): TimelineState {
        val clamped = positionMs.coerceIn(0L, state.totalDurationMs.coerceAtLeast(0L))
        return state.copy(playheadPositionMs = clamped)
    }

    fun setZoom(state: TimelineState, zoomLevel: Float): TimelineState {
        return state.copy(zoomLevel = zoomLevel.coerceIn(0.25f, 8.0f))
    }

    fun addClipToTrack(
        state: TimelineState,
        trackId: String,
        clip: Clip,
        snapThresholdMs: Long = 120L
    ): TimelineState {
        val updatedTracks = state.tracks.map { track ->
            if (track.id != trackId || track.isLocked) {
                track
            } else {
                val snappedStart = snapStartTime(
                    desiredStartMs = clip.startTimeMs,
                    existingClips = track.clips,
                    state = state,
                    thresholdMs = snapThresholdMs
                )
                val normalizedClip = clip.copy(trackId = track.id, startTimeMs = snappedStart)
                val nextClips = (track.clips + normalizedClip).sortedBy { it.startTimeMs }
                track.copy(clips = nextClips)
            }
        }
        return recalculateDuration(
            state.copy(
                tracks = updatedTracks,
                selectedClipId = clip.id,
                selectedTrackId = trackId
            )
        )
    }

    fun moveClip(
        state: TimelineState,
        clipId: String,
        targetTrackId: String,
        newStartTimeMs: Long,
        snapThresholdMs: Long = 120L
    ): TimelineState {
        var movingClip: Clip? = null
        val withoutClip = state.tracks.map { track ->
            val found = track.clips.firstOrNull { it.id == clipId }
            if (found != null) movingClip = found
            track.copy(clips = track.clips.filterNot { it.id == clipId })
        }

        val clipToPlace = movingClip ?: return state
        val updatedTracks = withoutClip.map { track ->
            if (track.id != targetTrackId || track.isLocked) {
                track
            } else {
                val snappedStart = snapStartTime(
                    desiredStartMs = newStartTimeMs.coerceAtLeast(0L),
                    existingClips = track.clips,
                    state = state,
                    thresholdMs = snapThresholdMs
                )
                val updated = clipToPlace.copy(trackId = track.id, startTimeMs = snappedStart)
                track.copy(clips = (track.clips + updated).sortedBy { it.startTimeMs })
            }
        }

        return recalculateDuration(
            state.copy(
                tracks = updatedTracks,
                selectedClipId = clipId,
                selectedTrackId = targetTrackId
            )
        )
    }

    fun removeClip(state: TimelineState, clipId: String): TimelineState {
        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) track else track.copy(clips = track.clips.filterNot { it.id == clipId })
        }
        val nextSelectedId = if (state.selectedClipId == clipId) null else state.selectedClipId
        return recalculateDuration(
            state.copy(
                tracks = updatedTracks,
                selectedClipId = nextSelectedId
            )
        )
    }

    fun recalculateDuration(state: TimelineState): TimelineState {
        val maxEnd = state.tracks
            .flatMap { it.clips }
            .maxOfOrNull { it.endTimeMs } ?: 0L
        return state.copy(
            totalDurationMs = maxEnd,
            playheadPositionMs = state.playheadPositionMs.coerceIn(0L, maxEnd)
        )
    }

    private fun snapStartTime(
        desiredStartMs: Long,
        existingClips: List<Clip>,
        state: TimelineState,
        thresholdMs: Long
    ): Long {
        val nonNegative = desiredStartMs.coerceAtLeast(0L)
        val snapTargets = buildList {
            add(0L)
            add(state.playheadPositionMs)
            if (state.snapToBeats) {
                state.beatMarkers.forEach { marker -> add(marker.timeMs) }
            }
            existingClips.forEach { clip ->
                add(clip.startTimeMs)
                add(clip.endTimeMs)
            }
        }
        val closest = snapTargets.minByOrNull { kotlin.math.abs(it - nonNegative) } ?: nonNegative
        return if (kotlin.math.abs(closest - nonNegative) <= thresholdMs) closest else nonNegative
    }
}
