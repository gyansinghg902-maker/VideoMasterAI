
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

enum class TrackType {
    VIDEO,
    AUDIO,
    IMAGE,
    TEXT,
    STICKER,
    OVERLAY,
    PIP
}

data class TimelineClip(
    val id: String = UUID.randomUUID().toString(),
    val mediaUri: Uri? = null,
    val uri: Uri? = mediaUri,
    val title: String = "Clip",
    val startMs: Long = 0L,
    val endMs: Long = 0L,
    val durationMs: Long = 0L,
    val sourceStartMs: Long = 0L,
    val sourceEndMs: Long = durationMs,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val isReversed: Boolean = false,
    val trackType: TrackType = TrackType.VIDEO,
    val appliedEffects: List<EffectItem> = emptyList(),
    val pipTransform: PipTransform = PipTransform()
)

data class TimelineTrack(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Track",
    val type: TrackType = TrackType.VIDEO,
    val clips: List<TimelineClip> = emptyList(),
    val isLocked: Boolean = false,
    val isMuted: Boolean = false,
    val isVisible: Boolean = true
)

data class TimelineState(
    val tracks: List<TimelineTrack> = emptyList(),
    val beatMarkersMs: List<Long> = emptyList(),
    val durationMs: Long = 0L,
    val playheadMs: Long = 0L,
    val zoom: Float = 1f,
    val stickerPlacements: List<StickerPlacement> = emptyList()
)

data class PipTransform(
    val offsetX: Float = 0.5f,
    val offsetY: Float = 0.5f,
    val scale: Float = 0.35f,
    val rotationDegrees: Float = 0f,
    val alpha: Float = 1f,
    val cornerRadiusPx: Float = 0f
)

data class TimelineMarker(
    val id: String = UUID.randomUUID().toString(),
    val timeMs: Long,
    val label: String = ""
)
