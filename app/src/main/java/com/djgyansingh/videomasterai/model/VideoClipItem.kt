package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class VideoClipItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri = Uri.EMPTY,
    val uriString: String = "",
    val title: String = "Video",

    val sourceDurationMs: Long = 10_000L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 10_000L,

    val speed: Float = 1f,
    val volume: Float = 1f,

    val rotationDeg: Int = 0,
    val flipHorizontal: Boolean = false,

    val cropZoom: Float = 1f,

    val filter: String = "None",
    val fx: String = "None",

    val exposure: Float = 0f,
    val saturation: Float = 1f,
    val warmth: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 1f,

    val reverse: Boolean = false,
    val isFrozenFrame: Boolean = false,

    val isMuted: Boolean = false,

    val transition: ClipTransitionType = ClipTransitionType.NONE
    val transitionDurationMs: Long = 0L,

    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    val curvePoints: List<Float> = SpeedCurvePreset.NORMAL.points,

    val chromaKeyEnabled: Boolean = false,
    val autoBgMatte: Boolean = false,

    val keyframes: List<ClipKeyframe> = emptyList()
) {
    val timelineDurationMs: Long
        get() = (
            (trimEndMs - trimStartMs)
                .coerceAtLeast(0L) /
                speed.coerceAtLeast(0.01f)
            ).toLong()
}
