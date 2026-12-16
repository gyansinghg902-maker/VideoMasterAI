package com.djgyansingh.videomasterai.effects

import com.djgyansingh.videomasterai.model.BlendMode
import com.djgyansingh.videomasterai.model.EffectCategory
import com.djgyansingh.videomasterai.model.EffectItem
import com.djgyansingh.videomasterai.model.StickerCategory
import com.djgyansingh.videomasterai.model.StickerItem
import com.djgyansingh.videomasterai.model.StickerPlacement
import com.djgyansingh.videomasterai.model.TimelineState
import java.util.UUID

class EffectsAndFiltersEngine {

    fun builtInEffects(): List<EffectItem> = listOf(
        EffectItem(
            id = "fx_cinematic_glow",
            name = "Cinema Halation",
            category = EffectCategory.CINEMATIC,
            shaderKey = "shader_halation_glow",
            defaultIntensity = 0.65f,
            isPro = false
        ),
        EffectItem(
            id = "fx_vhs_1998",
            name = "1998 VHS Tape",
            category = EffectCategory.RETRO_VHS,
            shaderKey = "shader_vhs_scanline",
            defaultIntensity = 0.8f,
            isPro = false
        ),
        EffectItem(
            id = "fx_cyber_rgb",
            name = "Cyber RGB Pulse",
            category = EffectCategory.GLITCH_CYBER,
            shaderKey = "shader_rgb_chromatic",
            defaultIntensity = 0.75f,
            isPro = true
        ),
        EffectItem(
            id = "fx_purple_neon",
            name = "Purple Neon Aura",
            category = EffectCategory.NEON_GLOW,
            shaderKey = "shader_neon_bloom_purple",
            defaultIntensity = 0.85f,
            isPro = true
        ),
        EffectItem(
            id = "fx_anamorphic_flare",
            name = "Anamorphic Flare",
            category = EffectCategory.LENS_OPTICS,
            shaderKey = "shader_anamorphic_streak",
            defaultIntensity = 0.7f,
            isPro = true
        ),
        EffectItem(
            id = "fx_dust_spark",
            name = "Golden Dust & Sparks",
            category = EffectCategory.PARTICLE_WEATHER,
            shaderKey = "shader_particles_spark",
            defaultIntensity = 0.6f,
            isPro = false
        ),
        EffectItem(
            id = "fx_beat_shake",
            name = "Beat Impact Shake",
            category = EffectCategory.MOTION_BLUR,
            shaderKey = "shader_impact_shake",
            defaultIntensity = 0.75f,
            isPro = false
        )
    )

    fun builtInStickers(): List<StickerItem> = listOf(
        StickerItem(
            id = "stk_fire_badge",
            name = "Trending Fire",
            category = StickerCategory.CAPTIONS_BADGES,
            assetPath = "stickers/trending_fire.webp",
            isAnimated = true
        ),
        StickerItem(
            id = "stk_arrow_pulse",
            name = "Pointer Arrow",
            category = StickerCategory.ARROWS_POINTERS,
            assetPath = "stickers/pointer_arrow.webp",
            isAnimated = true
        ),
        StickerItem(
            id = "stk_subscribe_glow",
            name = "Subscribe Neon",
            category = StickerCategory.SOCIAL_ICONS,
            assetPath = "stickers/subscribe_neon.webp",
            isAnimated = true
        ),
        StickerItem(
            id = "stk_star_burst",
            name = "Star Sparkle",
            category = StickerCategory.CELEBRATION,
            assetPath = "stickers/star_sparkle.webp",
            isAnimated = true
        ),
        StickerItem(
            id = "stk_hype_react",
            name = "Hype Reaction",
            category = StickerCategory.EMOJI_REACTION,
            assetPath = "stickers/hype_reaction.webp",
            isAnimated = false
        ),
        StickerItem(
            id = "stk_neon_frame",
            name = "Neon Frame",
            category = StickerCategory.NEON_SHAPES,
            assetPath = "stickers/neon_frame.webp",
            isAnimated = false
        )
    )

    fun effectsByCategory(category: EffectCategory): List<EffectItem> =
        builtInEffects().filter { it.category == category }

    fun stickersByCategory(category: StickerCategory): List<StickerItem> =
        builtInStickers().filter { it.category == category }

    fun applyEffectToClip(
        state: TimelineState,
        clipId: String,
        effect: EffectItem,
        intensity: Float? = null
    ): TimelineState {
        val safeIntensity = (intensity ?: effect.defaultIntensity).coerceIn(0f, 1f)
        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id != clipId) return@map clip
                    val filtered = clip.appliedEffects.filterNot {
                        it.effectId == effect.id || it.shaderKey == effect.shaderKey
                    }
                    clip.copy(
                        appliedEffects = filtered + effect.copy(defaultIntensity = safeIntensity)
                    )
                }
            )
        }
        return state.copy(tracks = updatedTracks)
    }

    fun removeEffectFromClip(
        state: TimelineState,
        clipId: String,
        effectId: String
    ): TimelineState {
        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id != clipId) clip
                    else clip.copy(
                        appliedEffects = clip.appliedEffects.filterNot { it.id == effectId || it.effectId == effectId }
                    )
                }
            )
        }
        return state.copy(tracks = updatedTracks)
    }

    fun addStickerPlacement(
        state: TimelineState,
        stickerId: String,
        startTimeOffsetMs: Long,
        durationMs: Long = 2_500L,
        posX: Float = 0.5f,
        posY: Float = 0.5f,
        scale: Float = 1f,
        rotationDegrees: Float = 0f,
        opacity: Float = 1f,
        blendMode: BlendMode = BlendMode.NORMAL
    ): TimelineState {
        val placement = StickerPlacement(
            id = UUID.randomUUID().toString(),
            stickerId = stickerId,
            startTimeOffsetMs = startTimeOffsetMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(200L),
            posX = posX.coerceIn(0f, 1f),
            posY = posY.coerceIn(0f, 1f),
            scale = scale.coerceIn(0.1f, 5f),
            rotationDegrees = rotationDegrees,
            opacity = opacity.coerceIn(0f, 1f),
            blendMode = blendMode
        )
        return state.copy(stickerPlacements = state.stickerPlacements + placement)
    }

    fun updateStickerPlacement(
        state: TimelineState,
        placementId: String,
        posX: Float? = null,
        posY: Float? = null,
        scale: Float? = null,
        rotationDegrees: Float? = null,
        opacity: Float? = null
    ): TimelineState {
        val updated = state.stickerPlacements.map { item ->
            if (item.id != placementId) item
            else item.copy(
                posX = (posX ?: item.posX).coerceIn(0f, 1f),
                posY = (posY ?: item.posY).coerceIn(0f, 1f),
                scale = (scale ?: item.scale).coerceIn(0.1f, 5f),
                rotationDegrees = rotationDegrees ?: item.rotationDegrees,
                opacity = (opacity ?: item.opacity).coerceIn(0f, 1f)
            )
        }
        return state.copy(stickerPlacements = updated)
    }

    fun removeStickerPlacement(
        state: TimelineState,
        placementId: String
    ): TimelineState {
        return state.copy(
            stickerPlacements = state.stickerPlacements.filterNot { it.id == placementId }
        )
    }
}
