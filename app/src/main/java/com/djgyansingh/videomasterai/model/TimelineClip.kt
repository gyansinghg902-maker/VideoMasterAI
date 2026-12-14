
package com.djgyansingh.videomasterai.model

import android.net.Uri

data class TimelineClip(
    val id: String = "",
    val uri: Uri,
    val title: String = "Video",
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val durationMs: Long = 0L,
    val trackIndex: Int = 0,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val rotation: Float = 0f,
    val isMuted: Boolean = false
) {
    val timelineDurationMs: Long
        get() = ((endTimeMs - startTimeMs).coerceAtLeast(0L) /
            speed.coerceAtLeast(0.01f)).toLong()
}
