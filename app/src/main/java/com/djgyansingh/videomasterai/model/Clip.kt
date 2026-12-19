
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
    val speedCurveType: SpeedCurveType = SpeedCurveType.NORMAL,
    val customSpeedFactor: Float = 1f,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val isReversed: Boolean = false,

    // Position and transform
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,

    // Crop and blend
    val cropRect: CropRect = CropRect(),
    val blendMode: BlendMode = BlendMode.NORMAL,

    // Effects and color
    val appliedEffects: List<EffectItem> = emptyList(),
    val colorGrading: ColorGradingParams = ColorGradingParams(),

    // Mask and chroma key
    val maskConfig: MaskConfig = MaskConfig(),
    val chromaKeyConfig: ChromaKeyConfig = ChromaKeyConfig(),

    // Transitions
    val incomingTransition: TransitionConfig? = null,
    val outgoingTransition: TransitionConfig? = null,

    // Picture in picture and animation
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
            customSpeedFactor.isFinite() &&
            customSpeedFactor > 0f &&
            volume.isFinite() &&
            volume >= 0f &&
            posX.isFinite() &&
            posY.isFinite() &&
            scale.isFinite() &&
            scale > 0f &&
            rotationDeg.isFinite() &&
            opacity.isFinite() &&
            opacity in 0f..1f &&
            (pipTransform == null || pipTransform.isValid) &&
            maskConfig.isValid &&
            chromaKeyConfig.isValid &&
            appliedEffects.all { it.isValid } &&
            keyframes.all { it.isValid }
}
