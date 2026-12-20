
package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.LayerType
import com.djgyansingh.videomasterai.model.TimelineState
import com.djgyansingh.videomasterai.model.TimelineTrack
import java.util.UUID

class LayerManager {

    fun addTrack(
        state: TimelineState,
        layerType: LayerType,
        customTitle: String? = null
    ): TimelineState {
        val sameTypeCount = state.tracks.count {
            it.layerType == layerType
        }

        val defaultTitle = when (layerType) {
            LayerType.VIDEO -> "Video Track ${sameTypeCount + 1}"
            LayerType.PIP -> "PIP Layer ${sameTypeCount + 1}"
            LayerType.TEXT -> "Text Layer ${sameTypeCount + 1}"
            LayerType.AUDIO -> "Audio Track ${sameTypeCount + 1}"
            LayerType.STICKER -> "Sticker Layer ${sameTypeCount + 1}"
            LayerType.IMAGE -> "Image Layer ${sameTypeCount + 1}"
            LayerType.VOICEOVER -> "Voiceover Track ${sameTypeCount + 1}"
            LayerType.SFX -> "SFX Track ${sameTypeCount + 1}"
        }

        val nextIndex =
            (state.tracks.maxOfOrNull { it.index } ?: -1) + 1

        val newTrack = TimelineTrack(
            id = UUID.randomUUID().toString(),
            layerType = layerType,
            index = nextIndex,
            title = customTitle
                ?.takeIf { it.isNotBlank() }
                ?: defaultTitle
        )

        return state.copy(
            tracks = state.tracks + newTrack,
            selectedTrackId = newTrack.id
        )
    }

    fun toggleTrackLock(
        state: TimelineState,
        trackId: String
    ): TimelineState {
        val updated = state.tracks.map { track ->
            if (track.id == trackId) {
                track.copy(isLocked = !track.isLocked)
            } else {
                track
            }
        }
        return state.copy(tracks = updated)
    }

    fun toggleTrackVisibility(
        state: TimelineState,
        trackId: String
    ): TimelineState {
        val updated = state.tracks.map { track ->
            if (track.id == trackId) {
                track.copy(isVisible = !track.isVisible)
            } else {
                track
            }
        }
        return state.copy(tracks = updated)
    }

    fun toggleTrackMute(
        state: TimelineState,
        trackId: String
    ): TimelineState {
        val updated = state.tracks.map { track ->
            if (track.id == trackId) {
                track.copy(isMuted = !track.isMuted)
            } else {
                track
            }
        }
        return state.copy(tracks = updated)
    }

    fun moveTrackOrder(
        state: TimelineState,
        trackId: String,
        moveUp: Boolean
    ): TimelineState {
        val sorted = state.tracks
            .sortedBy { it.index }
            .toMutableList()

        val currentIdx = sorted.indexOfFirst {
            it.id == trackId
        }

        if (currentIdx == -1) return state

        val targetIdx = if (moveUp) {
            currentIdx - 1
        } else {
            currentIdx + 1
        }

        if (targetIdx !in sorted.indices) return state

        val item = sorted.removeAt(currentIdx)
        sorted.add(targetIdx, item)

        val reindexed = sorted.mapIndexed { index, track ->
            track.copy(index = index)
        }

        return state.copy(tracks = reindexed)
    }

    fun activeClipsAt(
        state: TimelineState,
        timeMs: Long
    ): List<Pair<TimelineTrack, Clip>> {
        return state.tracks
            .sortedBy { it.index }
            .filter { it.isVisible }
            .flatMap { track ->
                track.clips
                    .filter { clip ->
                        timeMs >= clip.startTimeMs &&
                            timeMs < clip.endTimeMs
                    }
                    .map { clip -> track to clip }
            }
    }
}
