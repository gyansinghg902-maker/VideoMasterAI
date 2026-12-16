package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.BeatMarker
import com.djgyansingh.videomasterai.model.TimelineState
import java.util.UUID

class BeatMarkerManager {

    fun addBeatMarker(
        state: TimelineState,
        timeMs: Long,
        label: String = "Beat",
        isManual: Boolean = true,
        dedupeThresholdMs: Long = 80L
    ): TimelineState {
        val clampedTime = timeMs.coerceIn(0L, state.totalDurationMs.coerceAtLeast(timeMs))
        val duplicateExists = state.beatMarkers.any {
            kotlin.math.abs(it.timeMs - clampedTime) <= dedupeThresholdMs
        }
        if (duplicateExists) return state

        val nextIndex = state.beatMarkers.size + 1
        val resolvedLabel = if (label.isBlank()) "Beat $nextIndex" else label
        val marker = BeatMarker(
            id = UUID.randomUUID().toString(),
            timeMs = clampedTime,
            label = resolvedLabel,
            isManual = isManual
        )

        val sortedMarkers = (state.beatMarkers + marker).sortedBy { it.timeMs }
        return state.copy(beatMarkers = sortedMarkers)
    }

    fun removeBeatMarker(
        state: TimelineState,
        markerId: String
    ): TimelineState {
        val updated = state.beatMarkers.filterNot { it.id == markerId }
        return state.copy(beatMarkers = updated)
    }

    fun clearBeatMarkers(state: TimelineState): TimelineState {
        return state.copy(beatMarkers = emptyList())
    }

    fun toggleSnapToBeats(
        state: TimelineState,
        enabled: Boolean? = null
    ): TimelineState {
        val nextValue = enabled ?: !state.snapToBeats
        return state.copy(snapToBeats = nextValue)
    }

    fun findNearestBeatMs(
        state: TimelineState,
        targetTimeMs: Long,
        maxDistanceMs: Long = 150L
    ): Long? {
        if (state.beatMarkers.isEmpty()) return null
        val nearest = state.beatMarkers.minByOrNull { kotlin.math.abs(it.timeMs - targetTimeMs) } ?: return null
        return if (kotlin.math.abs(nearest.timeMs - targetTimeMs) <= maxDistanceMs) {
            nearest.timeMs
        } else {
            null
        }
    }

    fun splitClipAtBeats(
        state: TimelineState,
        clipId: String,
        clipEditEngine: ClipEditEngine = ClipEditEngine(),
        minClipDurationMs: Long = 150L
    ): TimelineState {
        val targetClip = state.tracks
            .flatMap { it.clips }
            .firstOrNull { it.id == clipId } ?: return state

        val beatTimesInClip = state.beatMarkers
            .map { it.timeMs }
            .filter { beatMs ->
                beatMs > targetClip.startTimeMs + minClipDurationMs &&
                    beatMs < targetClip.endTimeMs - minClipDurationMs
            }
            .sortedDescending()

        var workingState = state
        for (beatTime in beatTimesInClip) {
            workingState = clipEditEngine.splitClipAt(
                state = workingState,
                clipId = clipId,
                splitTimeMs = beatTime,
                minClipDurationMs = minClipDurationMs
            )
        }
        return workingState
    }
}
