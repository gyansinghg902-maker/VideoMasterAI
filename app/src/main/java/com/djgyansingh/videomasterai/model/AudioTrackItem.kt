
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val uri: Uri,
    val uriString: String,
    val type: String = "music",

    // Audio source duration
    val durationMs: Long = 0L,

    // Timeline position
    val positionMs: Long = 0L,

    // Source trimming
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,

    // Audio controls
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,

    // Beat markers
    val beatMarkersMs: List<Long> = emptyList(),

    // Audio processing
    val noiseReduction: Boolean = false
) {
    val trimmedDurationMs: Long
        get() = (trimEndMs - trimStartMs)
            .coerceAtLeast(0L)

    val timelineEndMs: Long
        get() = positionMs + trimmedDurationMs
}
