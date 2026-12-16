package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.BlendMode
import com.djgyansingh.videomasterai.model.ChromaKeyConfig
import com.djgyansingh.videomasterai.model.MaskConfig
import com.djgyansingh.videomasterai.model.MaskShapeType
import com.djgyansingh.videomasterai.model.TimelineState

class MaskAndChromaEngine {

    fun updateMaskConfig(
        state: TimelineState,
        clipId: String,
        maskConfig: MaskConfig
    ): TimelineState {
        val normalizedShape = if (!maskConfig.enabled) MaskShapeType.NONE else maskConfig.shape
        val sanitized = MaskConfig(
            enabled = maskConfig.enabled && normalizedShape != MaskShapeType.NONE,
            shape = normalizedShape,
            centerX = maskConfig.centerX.coerceIn(0f, 1f),
            centerY = maskConfig.centerY.coerceIn(0f, 1f),
            width = maskConfig.width.coerceIn(0.05f, 1f),
            height = maskConfig.height.coerceIn(0.05f, 1f),
            rotationDeg = normalizeAngle(maskConfig.rotationDeg),
            feather = maskConfig.feather.coerceIn(0f, 1f),
            invert = maskConfig.invert
        )

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) clip.copy(maskConfig = sanitized) else clip
                }
            )
        }
        return state.copy(tracks = updatedTracks)
    }

    fun clearMask(state: TimelineState, clipId: String): TimelineState {
        return updateMaskConfig(
            state = state,
            clipId = clipId,
            maskConfig = MaskConfig(enabled = false, shape = MaskShapeType.NONE)
        )
    }

    fun updateChromaKeyConfig(
        state: TimelineState,
        clipId: String,
        chromaConfig: ChromaKeyConfig
    ): TimelineState {
        val sanitized = ChromaKeyConfig(
            enabled = chromaConfig.enabled,
            keyColorArgb = chromaConfig.keyColorArgb,
            similarity = chromaConfig.similarity.coerceIn(0f, 1f),
            smoothness = chromaConfig.smoothness.coerceIn(0f, 1f),
            spillSuppression = chromaConfig.spillSuppression.coerceIn(0f, 1f)
        )

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) clip.copy(chromaKeyConfig = sanitized) else clip
                }
            )
        }
        return state.copy(tracks = updatedTracks)
    }

    fun updatePipTransformAndBlend(
        state: TimelineState,
        clipId: String,
        posX: Float? = null,
        posY: Float? = null,
        scale: Float? = null,
        rotationDeg: Float? = null,
        opacity: Float? = null,
        blendMode: BlendMode? = null
    ): TimelineState {
        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id != clipId) return@map clip
                    clip.copy(
                        posX = (posX ?: clip.posX).coerceIn(-2f, 2f),
                        posY = (posY ?: clip.posY).coerceIn(-2f, 2f),
                        scale = (scale ?: clip.scale).coerceIn(0.05f, 6f),
                        rotationDeg = normalizeAngle(rotationDeg ?: clip.rotationDeg),
                        opacity = (opacity ?: clip.opacity).coerceIn(0f, 1f),
                        blendMode = blendMode ?: clip.blendMode
                    )
                }
            )
        }
        return state.copy(tracks = updatedTracks)
    }

    private fun normalizeAngle(degrees: Float): Float {
        val mod = degrees % 360f
        return if (mod < 0f) mod + 360f else mod
    }
}
