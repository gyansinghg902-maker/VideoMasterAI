
package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.CropRect
import com.djgyansingh.videomasterai.model.MediaSourceType
import com.djgyansingh.videomasterai.model.TimelineState
import java.util.UUID

class ClipEditEngine {

    fun splitClipAt(
        state: TimelineState,
        clipId: String,
        splitTimeMs: Long,
        minClipDurationMs: Long = 100L
    ): TimelineState {
        var didSplit = false
        var rightClipId: String? = null

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track

            val newClips = buildList {
                for (clip in track.clips) {
                    val canSplit = clip.id == clipId &&
                        splitTimeMs > clip.startTimeMs + minClipDurationMs &&
                        splitTimeMs < clip.endTimeMs - minClipDurationMs

                    if (!canSplit) {
                        add(clip)
                        continue
                    }

                    didSplit = true
                    val leftDuration = splitTimeMs - clip.startTimeMs
                    val rightDuration = clip.durationMs - leftDuration

                    val leftClip = clip.copy(
                        durationMs = leftDuration,
                        sourceEndOffsetMs = clip.sourceStartOffsetMs + leftDuration
                    )

                    val rightId = UUID.randomUUID().toString()
                    rightClipId = rightId

                    val rightClip = clip.copy(
                        id = rightId,
                        startTimeMs = splitTimeMs,
                        durationMs = rightDuration,
                        sourceStartOffsetMs = clip.sourceStartOffsetMs + leftDuration,
                        incomingTransition = null,
                        keyframes = clip.keyframes.mapNotNull { kf ->
                            if (kf.timeOffsetMs >= leftDuration) {
                                kf.copy(timeOffsetMs = kf.timeOffsetMs - leftDuration)
                            } else {
                                null
                            }
                        }
                    )

                    add(leftClip)
                    add(rightClip)
                }
            }

            track.copy(clips = newClips)
        }

        if (!didSplit) return state

        return state.copy(
            tracks = updatedTracks,
            selectedClipId = rightClipId ?: state.selectedClipId
        )
    }

    fun trimClip(
        state: TimelineState,
        clipId: String,
        newStartTimeMs: Long,
        newDurationMs: Long,
        minClipDurationMs: Long = 100L
    ): TimelineState {
        val safeDuration = newDurationMs.coerceAtLeast(minClipDurationMs)
        val safeStart = newStartTimeMs.coerceAtLeast(0L)

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track

            val nextClips = track.clips.map { clip ->
                if (clip.id != clipId) {
                    clip
                } else {
                    val startDelta = safeStart - clip.startTimeMs
                    val updatedSourceStart =
                        (clip.sourceStartOffsetMs + startDelta).coerceAtLeast(0L)

                    clip.copy(
                        startTimeMs = safeStart,
                        durationMs = safeDuration,
                        sourceStartOffsetMs = updatedSourceStart,
                        sourceEndOffsetMs = updatedSourceStart + safeDuration
                    )
                }
            }

            track.copy(clips = nextClips)
        }

        return TimelineController().recalculateDuration(
            state.copy(tracks = updatedTracks)
        )
    }

    fun cropClip(
        state: TimelineState,
        clipId: String,
        cropRect: CropRect
    ): TimelineState {
        val safeLeft = cropRect.left.coerceIn(0f, 0.85f)
        val safeRight = cropRect.right.coerceIn(
            (safeLeft + 0.1f).coerceAtMost(1f),
            1f
        )
        val safeTop = cropRect.top.coerceIn(0f, 0.85f)
        val safeBottom = cropRect.bottom.coerceIn(
            (safeTop + 0.1f).coerceAtMost(1f),
            1f
        )

        val normalized = CropRect(
            left = safeLeft,
            top = safeTop,
            right = safeRight,
            bottom = safeBottom
        )

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track

            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) {
                        clip.copy(cropRect = normalized)
                    } else {
                        clip
                    }
                }
            )
        }

        return state.copy(tracks = updatedTracks)
    }

    fun mergeAdjacentClips(
        state: TimelineState,
        firstClipId: String,
        secondClipId: String,
        maxGapMs: Long = 50L
    ): TimelineState {
        var mergedId: String? = null

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track

            val sorted = track.clips.sortedBy { it.startTimeMs }
            val first = sorted.firstOrNull { it.id == firstClipId }
            val second = sorted.firstOrNull { it.id == secondClipId }

            if (first == null || second == null) return@map track

            val orderedPair =
                if (first.startTimeMs <= second.startTimeMs) {
                    first to second
                } else {
                    second to first
                }

            val (a, b) = orderedPair
            val gap = b.startTimeMs - a.endTimeMs

            if (gap !in -maxGapMs..maxGapMs) return@map track

            val newId = UUID.randomUUID().toString()
            mergedId = newId

            val mergedClip = a.copy(
                id = newId,
                durationMs = a.durationMs + b.durationMs,
                sourceEndOffsetMs =
                    a.sourceStartOffsetMs + a.durationMs + b.durationMs
            )

            val remaining = sorted.filterNot {
                it.id == a.id || it.id == b.id
            }

            track.copy(
                clips = (remaining + mergedClip).sortedBy { it.startTimeMs }
            )
        }

        val activeId = mergedId ?: return state

        return TimelineController().recalculateDuration(
            state.copy(
                tracks = updatedTracks,
                selectedClipId = activeId
            )
        )
    }

    fun toggleReverseClip(
        state: TimelineState,
        clipId: String
    ): TimelineState {
        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track

            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) {
                        clip.copy(isReversed = !clip.isReversed)
                    } else {
                        clip
                    }
                }
            )
        }

        return state.copy(tracks = updatedTracks)
    }

    fun duplicateClip(
        state: TimelineState,
        clipId: String
    ): TimelineState {
        var duplicatedId: String? = null

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track

            val sourceClip =
                track.clips.firstOrNull { it.id == clipId }
                    ?: return@map track

            val newId = UUID.randomUUID().toString()
            duplicatedId = newId

            val copyClip = sourceClip.copy(
                id = newId,
                startTimeMs = sourceClip.endTimeMs,
                incomingTransition = null,
                keyframes = emptyList()
            )

            track.copy(
                clips = (track.clips + copyClip).sortedBy { it.startTimeMs }
            )
        }

        val activeId = duplicatedId ?: return state

        return TimelineController().recalculateDuration(
            state.copy(
                tracks = updatedTracks,
                selectedClipId = activeId
            )
        )
    }

    fun createFreezeFrameClip(
        state: TimelineState,
        clipId: String,
        freezeAtTimeMs: Long,
        freezeDurationMs: Long = 2_000L
    ): TimelineState {
        var freezeId: String? = null
        val safeFreezeDuration = freezeDurationMs.coerceAtLeast(250L)

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track

            val target =
                track.clips.firstOrNull { it.id == clipId }
                    ?: return@map track

            val clampedOffset = (
                freezeAtTimeMs - target.startTimeMs
            ).coerceIn(0L, target.durationMs)

            val sourceFrameMs =
                target.sourceStartOffsetMs + clampedOffset

            val newId = UUID.randomUUID().toString()
            freezeId = newId

            val freezeClip = target.copy(
                id = newId,
                sourceType = MediaSourceType.FREEZE_FRAME,
                label = if (target.label.isBlank()) {
                    "Freeze"
                } else {
                    "${target.label} (Freeze)"
                },
                startTimeMs = target.endTimeMs,
                durationMs = safeFreezeDuration,
                sourceStartOffsetMs = sourceFrameMs,
                sourceEndOffsetMs = sourceFrameMs,
                isReversed = false,
                incomingTransition = null,
                keyframes = emptyList()
            )

            track.copy(
                clips = (track.clips + freezeClip).sortedBy { it.startTimeMs }
            )
        }

        val activeId = freezeId ?: return state

        return TimelineController().recalculateDuration(
            state.copy(
                tracks = updatedTracks,
                selectedClipId = activeId
            )
        )
    }
}
