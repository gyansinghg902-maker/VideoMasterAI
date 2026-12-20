
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class AudioTrackItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val uri: Uri,
    val uriString: String,
    val type: String = "music",

    // Timeline position and trimming
    val positionMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,

    // Audio properties
    val durationMs: Long = 0L,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val fadeInSec: Float = 0f,
    val fadeOutSec: Float = 0f,

    // Beat and audio processing
    val beatMarkersMs: List<Long> = emptyList(),
    val noiseReduction: Boolean = false
)
