
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID
import kotlin.math.roundToLong

data class TimelineClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri = Uri.EMPTY,
    val title: String = "Video",

    // Timeline positions
    val startMs: Long = 0L,
    val endMs: Long = 10_000L,

    // Source trimming positions
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10_000L,
    val durationMs: Long = 10_000L,

    // Track information
    val trackIndex: Int = 0,

    // Playback settings
    val speed: Float = 1f,
    val volume: Float = 1f,
    val rotation: Float = 0f,
    val isMuted: Boolean = false
) {

    /**
     * Original source duration after trimming.
     */
    val sourceDurationMs: Long
        get() = (trimEndMs - trimStartMs)
            .coerceAtLeast(0L)

    /**
     * Actual playback duration after speed adjustment.
     */
    val timelineDurationMs: Long
        get() {
            if (!speed.isFinite() || speed <= 0f) {
                return 0L
            }

            return (
                sourceDurationMs.toDouble() / speed.toDouble()
            ).roundToLong().coerceAtLeast(0L)
        }

    /**
     * Whether this clip contains valid export data.
     */
    val isValid: Boolean
        get() =
            id.isNotBlank() &&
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

    /**
     * Effective volume considering mute.
     */
    val effectiveVolume: Float
        get() = if (isMuted) 0f else volume.coerceIn(0f, 2f)

    /**
     * Safe rotation between 0 and 360 degrees.
     */
    val normalizedRotation: Float
        get() {
            if (!rotation.isFinite()) return 0f
            return ((rotation % 360f) + 360f) % 360f
        }

    /**
     * Create a modified copy with updated trim positions.
     */
    fun withTrim(
        newStartMs: Long,
        newEndMs: Long
    ): TimelineClip {
        require(newStartMs >= 0L)
        require(newEndMs > newStartMs)
        require(newEndMs <= durationMs)

        return copy(
            trimStartMs = newStartMs,
            trimEndMs = newEndMs,
            endMs = startMs + (
                (newEndMs - newStartMs).toDouble() /
                    speed.toDouble()
                ).roundToLong()
        )
    }

    /**
     * Create a modified copy with updated playback speed.
     */
    fun withSpeed(newSpeed: Float): TimelineClip {
        require(newSpeed.isFinite() && newSpeed in 0.25f..4f)

        val newDuration = (
            sourceDurationMs.toDouble() / newSpeed.toDouble()
        ).roundToLong()

        return copy(
            speed = newSpeed,
            endMs = startMs + newDuration
        )
    }

    /**
     * Create a modified copy with updated volume.
     */
    fun withVolume(newVolume: Float): TimelineClip {
        require(newVolume.isFinite() && newVolume in 0f..2f)

        return copy(volume = newVolume)
    }

    /**
     * Create a modified copy with updated rotation.
     */
    fun withRotation(degrees: Float): TimelineClip {
        require(degrees.isFinite())

        return copy(rotation = degrees)
    }

    /**
     * Toggle clip mute.
     */
    fun toggleMute(): TimelineClip =
        copy(isMuted = !isMuted)
}
