
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class TimelineClip(
    val id: String = UUID.randomUUID().toString(),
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
        get() {
            val safeSpeed = speed
                .takeIf { it.isFinite() && it > 0f } ?: 1f

            return ((endMs - startMs).coerceAtLeast(0L) /
                safeSpeed).toLong()
        }

    val sourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)

    val isValid: Boolean
        get() = uri != Uri.EMPTY &&
            endMs > startMs &&
            trimStartMs >= 0L &&
            trimEndMs > trimStartMs &&
            durationMs >= trimEndMs &&
            trackIndex >= 0 &&
            speed.isFinite() &&
            speed > 0f &&
            volume.isFinite() &&
            rotation.isFinite()
}
