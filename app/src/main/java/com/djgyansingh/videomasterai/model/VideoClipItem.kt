
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class VideoClipItem(
    val id: String = UUID.randomUUID().toString(),

    val uri: Uri,
    val uriString: String = uri.toString(),

    val title: String = "Video Clip",

    val sourceDurationMs: Long = 10_000L,

    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,

    val volume: Float = 1f,
    val isMuted: Boolean = false,

    val speed: Float = 1f,
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.NORMAL,
    val curvePoints: List<Float> = listOf(1f, 1f, 1f, 1f),

    val reverse: Boolean = false,
    val isFrozenFrame: Boolean = false,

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

    val transition: TransitionType = TransitionType.NONE,
    val transitionDurationMs: Long = 0L,

    val chromaKeyEnabled: Boolean = false,
    val autoBgMatte: Boolean = false,

    val keyframes: List<ClipKeyframe> = emptyList()
)
