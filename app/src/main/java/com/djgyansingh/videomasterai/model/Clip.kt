
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

enum class LayerType {
    VIDEO,
    AUDIO,
    IMAGE,
    TEXT,
    STICKER,
    PIP
}

data class Clip(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri = Uri.EMPTY,
    val title: String = "Clip",
    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val sourceStartMs: Long = 0L,
    val sourceEndMs: Long = 0L,
    val durationMs: Long = 0L,
    val trackId: String = "video_0",
    val layerType: LayerType = LayerType.VIDEO,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val isReversed: Boolean = false
) {
    val timelineDurationMs: Long
        get() = (endTimeMs - startTimeMs).coerceAtLeast(0L)

    val sourceDurationMs: Long
        get() = (sourceEndMs - sourceStartMs).coerceAtLeast(0L)
}
