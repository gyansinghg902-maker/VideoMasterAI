
package com.djgyansingh.videomasterai.model

import android.net.Uri

data class TimelineClip(
    val id: String = "",
    val uri: Uri = Uri.EMPTY,
    val title: String = "Video",
    val startMs: Long = 0L,
    val endMs: Long = 10_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10_000L,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val rotation: Float = 0f,
    val isMuted: Boolean = false
)

fun trimClip(
    clips: List<TimelineClip>,
    clipId: String,
    newStartMs: Long,
    newEndMs: Long
): List<TimelineClip> {

    val safeStart = newStartMs.coerceAtLeast(0L)
    val safeEnd = newEndMs.coerceAtLeast(0L)

    if (safeEnd <= safeStart + 200L) return clips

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
