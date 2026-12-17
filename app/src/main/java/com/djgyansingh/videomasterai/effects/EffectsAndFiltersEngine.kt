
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
        EffectItem("fx_cinematic_glow", "Cinema Halation", EffectCategory.CINEMATIC, "shader_halation_glow", 0.65f),
        EffectItem("fx_vhs_1998", "1998 VHS Tape", EffectCategory.RETRO_VHS, "shader_vhs_scanline", 0.8f),
        EffectItem("fx_cyber_rgb", "Cyber RGB Pulse", EffectCategory.GLITCH_CYBER, "shader_rgb_chromatic", 0.75f, true),
        EffectItem("fx_purple_neon", "Purple Neon Aura", EffectCategory.NEON_GLOW, "shader_neon_bloom_purple", 0.85f, true),
        EffectItem("fx_anamorphic_flare", "Anamorphic Flare", EffectCategory.LENS_OPTICS, "shader_anamorphic_streak", 0.7f, true),
        EffectItem("fx_dust_spark", "Golden Dust & Sparks", EffectCategory.PARTICLE_WEATHER, "shader_particles_spark", 0.6f),
        EffectItem("fx_beat_shake", "Beat Impact Shake", EffectCategory.MOTION_BLUR, "shader_impact_shake", 0.75f)
    )

    fun builtInStickers(): List<StickerItem> = listOf(
        StickerItem("stk_fire_badge", "Trending Fire", StickerCategory.CAPTIONS_BADGES, "stickers/trending_fire.webp", true),
        StickerItem("stk_arrow_pulse", "Pointer Arrow", StickerCategory.ARROWS_POINTERS, "stickers/pointer_arrow.webp", true),
        StickerItem("stk_subscribe_glow", "Subscribe Neon", StickerCategory.SOCIAL_ICONS, "stickers/subscribe_neon.webp", true),
        StickerItem("stk_star_burst", "Star Sparkle", StickerCategory.CELEBRATION, "stickers/star_sparkle.webp", true),
        StickerItem("stk_hype_react", "Hype Reaction", StickerCategory.EMOJI_REACTION, "stickers/hype_reaction.webp"),
        StickerItem("stk_neon_frame", "Neon Frame", StickerCategory.NEON_SHAPES, "stickers/neon_frame.webp")
    )

    fun effectsByCategory(category: EffectCategory) =
        builtInEffects().filter { it.category == category }

    fun stickersByCategory(category: StickerCategory) =
        builtInStickers().filter { it.category == category }

    fun applyEffectToClip(
        state: TimelineState,
        clipId: String,
        effect: EffectItem,
        intensity: Float? = null
    ): TimelineState {
        val safeIntensity = (intensity ?: effect.defaultIntensity).coerceIn(0f, 1f)

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) {
                track
            } else {
                track.copy(
                    clips = track.clips.map { clip ->
                        if (clip.id != clipId) {
                            clip
                        } else {
                            val filtered = clip.appliedEffects.filterNot {
                                it.id == effect.id || it.shaderKey == effect.shaderKey
                            }
                            clip.copy(
                                appliedEffects = filtered + effect.copy(
                                    defaultIntensity = safeIntensity
                                )
                            )
                        }
                    }
                )
            }
        }

        return state.copy(tracks = updatedTracks)
    }

    fun removeEffectFromClip(
        state: TimelineState,
        clipId: String,
        effectId: String
    ): TimelineState {
        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) track
            else track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id != clipId) clip
                    else clip.copy(
                        appliedEffects = clip.appliedEffects.filterNot {
                            it.id == effectId
                        }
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
        durationMs: Long = 2500L,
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

        return state.copy(
            stickerPlacements = state.stickerPlacements + placement
        )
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
            stickerPlacements = state.stickerPlacements.filterNot {
                it.id == placementId
            }
        )
    }
}
