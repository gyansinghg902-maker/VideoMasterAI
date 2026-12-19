
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

enum class LayerType {
    VIDEO,
    AUDIO,
    IMAGE,
    TEXT,
    STICKER,
    OVERLAY,
    PIP
}

enum class MediaSourceType {
    LOCAL,
    GENERATED_AI,
    ONLINE,
    IMPORTED
}

data class Clip(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String = "video_0",
    val layerType: LayerType = LayerType.VIDEO,
    val sourceType: MediaSourceType = MediaSourceType.LOCAL,
    val uri: Uri = Uri.EMPTY,
    val title: String = "Clip",

    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,

    val sourceStartMs: Long = 0L,
    val sourceEndMs: Long = 0L,
    val durationMs: Long = 0L,

    val speed: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val isReversed: Boolean = false,

    val appliedEffects: List<EffectItem> = emptyList(),
    val pipTransform: PipTransform? = null,
    val keyframes: List<Keyframe> = emptyList()
) {
    val timelineDurationMs: Long
        get() = (endTimeMs - startTimeMs).coerceAtLeast(0L)

    val sourceDurationMs: Long
        get() = if (sourceEndMs > sourceStartMs) {
            sourceEndMs - sourceStartMs
        } else {
            durationMs.coerceAtLeast(0L)
        }

    val trimStartMs: Long
        get() = sourceStartMs

    val trimEndMs: Long
        get() = if (sourceEndMs > sourceStartMs) {
            sourceEndMs
        } else {
            durationMs.coerceAtLeast(0L)
        }

    val sourceUri: String
        get() = uri.toString()

    val label: String
        get() = title

    val sourceStartOffsetMs: Long
        get() = sourceStartMs

    val sourceEndOffsetMs: Long
        get() = sourceEndMs

    val isValid: Boolean
        get() = id.isNotBlank() &&
            trackId.isNotBlank() &&
            startTimeMs >= 0L &&
            endTimeMs >= startTimeMs &&
            sourceStartMs >= 0L &&
            sourceEndMs >= sourceStartMs &&
            durationMs >= 0L &&
            speed.isFinite() &&
            speed > 0f &&
            volume.isFinite() &&
            volume >= 0f &&
            (pipTransform == null || pipTransform.isValid) &&
            appliedEffects.all { it.isValid } &&
            keyframes.all { it.isValid }
}
