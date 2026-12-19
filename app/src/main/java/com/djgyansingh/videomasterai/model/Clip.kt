
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class Clip(
    val id: String = UUID.randomUUID().toString(),
    val trackId: String = "video_0",
    val layerType: LayerType = LayerType.VIDEO,
    val sourceType: MediaSourceType = MediaSourceType.LOCAL,
    val uri: Uri = Uri.EMPTY,
    val title: String = "Clip",
    val sourceUri: String = uri.toString(),
    val label: String = title,

    val startTimeMs: Long = 0L,
    val endTimeMs: Long = 0L,
    val sourceStartMs: Long = 0L,
    val sourceEndMs: Long = 0L,
    val sourceStartOffsetMs: Long = sourceStartMs,
    val sourceEndOffsetMs: Long = sourceEndMs,
    val durationMs: Long = 0L,

    val speed: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val isReversed: Boolean = false,

    val incomingTransition: TransitionConfig? = null,
    val outgoingTransition: TransitionConfig? = null,

    val cropRect: CropRect = CropRect(),
    val colorGrading: ColorGradingParams = ColorGradingParams(),

    val maskConfig: MaskConfig = MaskConfig(),
    val chromaKeyConfig: ChromaKeyConfig = ChromaKeyConfig(),

    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL,

    val speedCurveType: SpeedCurveType = SpeedCurveType.NORMAL,
    val customSpeedFactor: Float = 1f,

    val appliedEffects: List<EffectItem> = emptyList(),
    val pipTransform: PipTransform? = null,
    val keyframes: List<Keyframe> = emptyList()
) {
    val timelineDurationMs: Long
        get() = (endTimeMs - startTimeMs).coerceAtLeast(0L)

    val sourceDurationMs: Long
        get() = if (sourceEndOffsetMs > sourceStartOffsetMs) {
            sourceEndOffsetMs - sourceStartOffsetMs
        } else {
            durationMs.coerceAtLeast(0L)
        }

    val trimStartMs: Long
        get() = sourceStartOffsetMs

    val trimEndMs: Long
        get() = if (sourceEndOffsetMs > sourceStartOffsetMs) {
            sourceEndOffsetMs
        } else {
            durationMs.coerceAtLeast(0L)
        }

    val isValid: Boolean
        get() = id.isNotBlank() &&
            trackId.isNotBlank() &&
            startTimeMs >= 0L &&
            endTimeMs >= startTimeMs &&
            sourceStartOffsetMs >= 0L &&
            sourceEndOffsetMs >= sourceStartOffsetMs &&
            durationMs >= 0L &&
            speed.isFinite() &&
            speed > 0f &&
            volume.isFinite() &&
            volume >= 0f &&
            posX.isFinite() &&
            posY.isFinite() &&
            scale.isFinite() &&
            scale > 0f &&
            rotationDeg.isFinite() &&
            opacity.isFinite() &&
            opacity in 0f..1f &&
            customSpeedFactor.isFinite() &&
            (pipTransform == null || pipTransform.isValid) &&
            appliedEffects.all { it.isValid } &&
            keyframes.all { it.isValid }
}
