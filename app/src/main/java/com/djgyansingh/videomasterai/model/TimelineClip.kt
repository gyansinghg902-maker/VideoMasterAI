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
    // Actual timeline duration after trimming and speed adjustment.
    val timelineDurationMs: Long
        get() {
            val safeSpeed = speed
                .takeIf { it.isFinite() && it > 0f } ?: 1f

            val trimmedDuration = (trimEndMs - trimStartMs)
                .coerceAtLeast(0L)

            return (trimmedDuration / safeSpeed)
                .toLong()
                .coerceAtLeast(0L)
        }

    // Original source duration selected by trim points.
    val sourceDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)

    val isValid: Boolean
        get() =
            uri != Uri.EMPTY &&
            startMs >= 0L &&
            endMs > startMs &&
            trimStartMs >= 0L &&
            trimEndMs > trimStartMs &&
            durationMs >= trimEndMs &&
            trackIndex >= 0 &&
            speed.isFinite() &&
            speed in 0.25f..4f &&
            volume.isFinite() &&
            volume in 0f..2f &&
            rotation.isFinite()
}
