
package com.djgyansingh.videomasterai.timeline

import com.djgyansingh.videomasterai.settings.EditorSettings
import com.djgyansingh.videomasterai.settings.OverlayTrackHeight
import kotlin.math.abs

data class TimelineClip(
    val id: String,
    val startMs: Long,
    val durationMs: Long
) {
    init {
        require(id.isNotBlank())
        require(startMs >= 0L)
        require(durationMs >= 100L)
    }

    val endMs: Long
        get() = startMs + durationMs
}

object TimelineEngine {

    private const val MIN_DURATION_MS = 100L
    private const val SNAP_THRESHOLD_MS = 120L

    fun totalDurationMs(clips: List<TimelineClip>): Long =
        clips.maxOfOrNull { it.endMs } ?: 0L

    fun findClip(
        clips: List<TimelineClip>,
        id: String
    ): TimelineClip? = clips.firstOrNull { it.id == id }

    fun moveClip(
        clips: List<TimelineClip>,
        clipId: String,
        newStartMs: Long,
        editorSettings: EditorSettings,
        playheadMs: Long = 0L
    ): List<TimelineClip> {
        val target = findClip(clips, clipId) ?: return clips
        val others = clips.filterNot { it.id == clipId }

        val snapped = snapTimeMs(
            candidateTimeMs = newStartMs,
            otherClips = others,
            playheadMs = playheadMs,
            editorSettings = editorSettings
        )

        return clips.map { clip ->
            if (clip.id == target.id) {
                clip.copy(startMs = snapped)
            } else {
                clip
            }
        }
    }

    fun deleteClip(
        clips: List<TimelineClip>,
        clipIdToDelete: String,
        editorSettings: EditorSettings
    ): List<TimelineClip> {
        val target = findClip(clips, clipIdToDelete) ?: return clips
        val remaining = clips.filterNot { it.id == clipIdToDelete }

        if (!editorSettings.autoRipple) return remaining

        return remaining.map { clip ->
            if (clip.startMs >= target.endMs) {
                clip.copy(
                    startMs = (clip.startMs - target.durationMs)
                        .coerceAtLeast(0L)
                )
            } else {
                clip
            }
        }
    }

    fun resizeClipDuration(
        clips: List<TimelineClip>,
        clipId: String,
        newDurationMs: Long,
        editorSettings: EditorSettings
    ): List<TimelineClip> {
        val target = findClip(clips, clipId) ?: return clips
        val safeDuration = newDurationMs.coerceAtLeast(MIN_DURATION_MS)
        val delta = safeDuration - target.durationMs

        return clips.map { clip ->
            when {
                clip.id == clipId ->
                    clip.copy(durationMs = safeDuration)

                editorSettings.autoRipple &&
                    clip.startMs >= target.endMs ->
                    clip.copy(
                        startMs = (clip.startMs + delta).coerceAtLeast(0L)
                    )

                else -> clip
            }
        }
    }

    fun trimClip(
        clips: List<TimelineClip>,
        clipId: String,
        trimStartMs: Long,
        trimEndMs: Long,
        editorSettings: EditorSettings
    ): List<TimelineClip> {
        val target = findClip(clips, clipId) ?: return clips

        if (target.durationMs < MIN_DURATION_MS * 2L) return clips

        val start = trimStartMs.coerceIn(
            0L,
            target.durationMs - MIN_DURATION_MS
        )

        val end = trimEndMs.coerceIn(
            start + MIN_DURATION_MS,
            target.durationMs
        )

        val removedDuration = target.durationMs - (end - start)

        return clips.map { clip ->
            when {
                clip.id == clipId ->
                    clip.copy(
                        startMs = clip.startMs + start,
                        durationMs = end - start
                    )

                editorSettings.autoRipple &&
                    clip.startMs >= target.endMs ->
                    clip.copy(
                        startMs = (clip.startMs - removedDuration)
                            .coerceAtLeast(0L)
                    )

                else -> clip
            }
        }
    }

    fun splitClip(
        clips: List<TimelineClip>,
        clipId: String,
        splitOffsetMs: Long
    ): List<TimelineClip> {
        val target = findClip(clips, clipId) ?: return clips

        if (target.durationMs < MIN_DURATION_MS * 2L) return clips

        val split = splitOffsetMs.coerceIn(
            MIN_DURATION_MS,
            target.durationMs - MIN_DURATION_MS
        )

        val existingIds = clips.map { it.id }.toSet()
        val newId = uniqueId("${target.id}_split", existingIds)

        val first = target.copy(durationMs = split)

        val second = target.copy(
            id = newId,
            startMs = target.startMs + split,
            durationMs = target.durationMs - split
        )

        val index = clips.indexOfFirst { it.id == clipId }
        if (index < 0) return clips

        return clips.toMutableList().apply {
            set(index, first)
            add(index + 1, second)
        }
    }

    fun duplicateClip(
        clips: List<TimelineClip>,
        clipId: String
    ): List<TimelineClip> {
        val target = findClip(clips, clipId) ?: return clips
        val existingIds = clips.map { it.id }.toSet()

        val duplicate = target.copy(
            id = uniqueId("${target.id}_copy", existingIds),
            startMs = target.endMs
        )

        return clips + duplicate
    }

    fun snapTimeMs(
        candidateTimeMs: Long,
        otherClips: List<TimelineClip>,
        playheadMs: Long,
        editorSettings: EditorSettings,
        snapThresholdMs: Long = SNAP_THRESHOLD_MS
    ): Long {
        val candidate = candidateTimeMs.coerceAtLeast(0L)

        if (!editorSettings.objectSnapping) return candidate

        val threshold = snapThresholdMs.coerceAtLeast(0L)

        val targets = buildList {
            add(0L)
            add(playheadMs.coerceAtLeast(0L))

            otherClips.forEach { clip ->
                add(clip.startMs)
                add(clip.endMs)
            }
        }

        val nearest = targets.minByOrNull { target ->
            abs(candidate - target)
        } ?: return candidate

        return if (abs(candidate - nearest) <= threshold) {
            nearest
        } else {
            candidate
        }
    }

    fun overlayTrackHeightDp(
        height: OverlayTrackHeight
    ): Float = when (height) {
        OverlayTrackHeight.COMPACT -> 36f
        OverlayTrackHeight.SMALL -> 48f
        OverlayTrackHeight.MEDIUM -> 64f
        OverlayTrackHeight.LARGE -> 84f
    }

    private fun uniqueId(
        base: String,
        existingIds: Set<String>
    ): String {
        if (base !in existingIds) return base

        var index = 2
        var candidate = "${base}_$index"

        while (candidate in existingIds) {
            index++
            candidate = "${base}_$index"
        }

        return candidate
    }
}
