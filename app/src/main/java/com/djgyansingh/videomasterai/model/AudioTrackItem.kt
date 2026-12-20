
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val uri: Uri,
    val uriString: String,
    val type: String = "music",
    val durationMs: Long = 0L,
    val positionMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,
    val beatMarkersMs: List<Long> = emptyList(),
    val noiseReduction: Boolean = false
) {
    val trimmedDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)

    val timelineEndMs: Long
        get() = positionMs + trimmedDurationMs

    val isValid: Boolean
        get() = durationMs >= 0L &&
            trimStartMs >= 0L &&
            trimEndMs >= trimStartMs &&
            volume.isFinite() &&
            fadeInSec.isFinite() &&
            fadeOutSec.isFinite()
}
