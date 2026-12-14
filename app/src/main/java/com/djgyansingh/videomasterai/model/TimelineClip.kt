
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
    val durationMs: Long = 10_000L,
    val trackIndex: Int = 0,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val rotation: Float = 0f,
    val isMuted: Boolean = false
) {
    val timelineDurationMs: Long
        get() = (
            (endMs - startMs).coerceAtLeast(0L) /
                speed.coerceAtLeast(0.01f)
            ).toLong()
}
