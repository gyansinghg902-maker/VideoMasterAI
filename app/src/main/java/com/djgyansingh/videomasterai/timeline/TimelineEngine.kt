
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
        require(id.isNotBlank()) {
            "Clip ID cannot be blank"
        }
        require(startMs >= 0L) {
            "Clip start time cannot be negative"
        }
        require(durationMs >= 100L) {
            "Clip duration must be at least 100ms"
        }
    }

    val endMs: Long
        get() = startMs + durationMs
}

object TimelineEngine {

    /**
     * Delete clip with optional Auto-Ripple.
     */
    fun deleteClip(
        clips: List<TimelineClip>,
        clipIdToDelete: String,
        editorSettings: EditorSettings
    ): List<TimelineClip> {

        val target = clips.find {
            it.id == clipIdToDelete
        } ?: return clips

        val remaining = clips.filterNot {
            it.id == clipIdToDelete
        }

        if (!editorSettings.autoRipple) {
            return remaining
        }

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

    /**
     * Resize clip duration with optional Auto-Ripple.
     */
    fun resizeClipDuration(
        clips: List<TimelineClip>,
        clipId: String,
        newDurationMs: Long,
        editorSettings: EditorSettings
    ): List<TimelineClip> {

        val safeDuration = newDurationMs.coerceAtLeast(100L)

        val target = clips.find {
            it.id == clipId
        } ?: return clips

        val deltaMs = safeDuration - target.durationMs

        return clips.map { clip ->
            when {
                clip.id == clipId -> {
                    clip.copy(durationMs = safeDuration)
                }

                editorSettings.autoRipple &&
                    clip.startMs >= target.endMs -> {

                    clip.copy(
                        startMs = (clip.startMs + deltaMs)
                            .coerceAtLeast(0L)
                    )
                }

                else -> clip
            }
        }
    }

    /**
     * Snap time to nearest timeline target.
     */
    fun snapTimeMs(
        candidateTimeMs: Long,
        otherClips: List<TimelineClip>,
        playheadMs: Long,
        editorSettings: EditorSettings,
        snapThresholdMs: Long = 120L
    ): Long {

        val candidate = candidateTimeMs.coerceAtLeast(0L)

        if (!editorSettings.objectSnapping) {
            return candidate
        }

        val threshold = snapThresholdMs.coerceAtLeast(0L)

        val snapTargets = buildList {
            add(0L)
            add(playheadMs.coerceAtLeast(0L))

            otherClips.forEach { clip ->
                add(clip.startMs)
                add(clip.endMs)
            }
        }

        var bestTarget = candidate
        var smallestDiff = threshold + 1L

        snapTargets.forEach { target ->

            val diff = abs(candidate - target)

            if (diff <= threshold && diff < smallestDiff) {
                smallestDiff = diff
                bestTarget = target
            }
        }

        return bestTarget
    }

    /**
     * Get overlay track height in DP.
     */
    fun overlayTrackHeightDp(
        height: OverlayTrackHeight
    ): Float {
        return when (height) {
            OverlayTrackHeight.COMPACT -> 36f
            OverlayTrackHeight.SMALL -> 48f
            OverlayTrackHeight.MEDIUM -> 64f
            OverlayTrackHeight.LARGE -> 84f
        }
    }
}
