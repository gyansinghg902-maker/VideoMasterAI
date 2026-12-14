
package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.TimelineClip

object VideoEditorEngine {

    fun trimClip(
        clips: List<TimelineClip>,
        clipId: String,
        newStartMs: Long,
        newEndMs: Long
    ): List<TimelineClip> {

        val safeStart = newStartMs.coerceAtLeast(0L)
        val safeEnd = newEndMs.coerceAtLeast(0L)

        if (safeEnd <= safeStart + 200L) {
            return clips
        }

        return clips.map { clip ->
            if (clip.id == clipId) {
                clip.copy(
                    startMs = safeStart,
                    endMs = safeEnd
                )
            } else {
                clip
            }
        }
    }

    fun deleteClip(
        clips: List<TimelineClip>,
        clipId: String
    ): List<TimelineClip> {
        return clips.filterNot { it.id == clipId }
    }

    fun moveClip(
        clips: List<TimelineClip>,
        clipId: String,
        newStartMs: Long
    ): List<TimelineClip> {
        val safeStart = newStartMs.coerceAtLeast(0L)

        return clips.map { clip ->
            if (clip.id == clipId) {
                val duration = (clip.endMs - clip.startMs).coerceAtLeast(0L)

                clip.copy(
                    startMs = safeStart,
                    endMs = safeStart + duration
                )
            } else {
                clip
            }
        }
    }

    fun updateVolume(
        clips: List<TimelineClip>,
        clipId: String,
        volume: Float
    ): List<TimelineClip> {
        return clips.map { clip ->
            if (clip.id == clipId) {
                clip.copy(volume = volume.coerceIn(0f, 1f))
            } else {
                clip
            }
        }
    }

    fun updateSpeed(
        clips: List<TimelineClip>,
        clipId: String,
        speed: Float
    ): List<TimelineClip> {
        return clips.map { clip ->
            if (clip.id == clipId) {
                clip.copy(speed = speed.coerceIn(0.25f, 4f))
            } else {
                clip
            }
        }
    }

    fun muteClip(
        clips: List<TimelineClip>,
        clipId: String,
        muted: Boolean
    ): List<TimelineClip> {
        return clips.map { clip ->
            if (clip.id == clipId) {
                clip.copy(isMuted = muted)
            } else {
                clip
            }
        }
    }
}
