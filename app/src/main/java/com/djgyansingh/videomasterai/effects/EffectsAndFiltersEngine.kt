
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
            defaultIntensity = 0.65f
        ),
        EffectItem(
            id = "fx_vhs_1998",
            name = "1998 VHS Tape",
            category = EffectCategory.RETRO_VHS,
            shaderKey = "shader_vhs_scanline",
            defaultIntensity = 0.8f
        ),
        EffectItem(
            id = "fx_cyber_rgb",
            name = "Cyber RGB Pulse",
            category = EffectCategory.GLITCH_CYBER,
            shaderKey = "shader_rgb_chromatic",
            defaultIntensity = 0.75f,
            isPremium = true
        ),
        EffectItem(
            id = "fx_purple_neon",
            name = "Purple Neon Aura",
            category = EffectCategory.NEON_GLOW,
            shaderKey = "shader_neon_bloom_purple",
            defaultIntensity = 0.85f,
            isPremium = true
        ),
        EffectItem(
            id = "fx_anamorphic_flare",
            name = "Anamorphic Flare",
            category = EffectCategory.LENS_OPTICS,
            shaderKey = "shader_anamorphic_streak",
            defaultIntensity = 0.7f,
            isPremium = true
        ),
        EffectItem(
            id = "fx_dust_spark",
            name = "Golden Dust & Sparks",
            category = EffectCategory.PARTICLE_WEATHER,
            shaderKey = "shader_particles_spark",
            defaultIntensity = 0.6f
        ),
        EffectItem(
            id = "fx_beat_shake",
            name = "Beat Impact Shake",
            category = EffectCategory.MOTION_BLUR,
            shaderKey = "shader_impact_shake",
            defaultIntensity = 0.75f
        )
    )

    fun builtInStickers(): List<StickerItem> = listOf(
        StickerItem(
            id = "stk_fire_badge",
            name = "Trending Fire",
            category = StickerCategory.CAPTIONS_BADGES,
            assetPath = "stickers/trending_fire.webp",
            isPremium = true
        ),
        StickerItem(
            id = "stk_arrow_pulse",
            name = "Pointer Arrow",
            category = StickerCategory.ARROWS_POINTERS,
            assetPath = "stickers/pointer_arrow.webp",
            isPremium = true
        ),
        StickerItem(
            id = "stk_subscribe_glow",
            name = "Subscribe Neon",
            category = StickerCategory.SOCIAL_ICONS,
            assetPath = "stickers/subscribe_neon.webp",
            isPremium = true
        ),
        StickerItem(
            id = "stk_star_burst",
            name = "Star Sparkle",
            category = StickerCategory.CELEBRATION,
            assetPath = "stickers/star_sparkle.webp",
            isPremium = true
        ),
        StickerItem(
            id = "stk_hype_react",
            name = "Hype Reaction",
            category = StickerCategory.EMOJI_REACTION,
            assetPath = "stickers/hype_reaction.webp"
        ),
        StickerItem(
            id = "stk_neon_frame",
            name = "Neon Frame",
            category = StickerCategory.NEON_SHAPES,
            assetPath = "stickers/neon_frame.webp"
        )
    )

    fun effectsByCategory(
        category: EffectCategory
    ): List<EffectItem> {
        return builtInEffects().filter { it.category == category }
    }

    fun stickersByCategory(
        category: StickerCategory
    ): List<StickerItem> {
        return builtInStickers().filter { it.category == category }
    }

    fun applyEffectToClip(
        state: TimelineState,
        clipId: String,
        effect: EffectItem,
        intensity: Float? = null
    ): TimelineState {
        val safeIntensity = (intensity ?: effect.defaultIntensity)
            .takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f)
            ?: effect.defaultIntensity.coerceIn(0f, 1f)

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) {
                track
            } else {
                track.copy(
                    clips = track.clips.map { clip ->
                        if (clip.id != clipId) {
                            clip
                        } else {
                            val remainingEffects =
                                clip.appliedEffects.filterNot {
                                    it.id == effect.id ||
                                        it.shaderKey == effect.shaderKey
                                }

                            clip.copy(
                                appliedEffects = remainingEffects +
                                    effect.copy(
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
            if (track.isLocked) {
                track
            } else {
                track.copy(
                    clips = track.clips.map { clip ->
                        if (clip.id != clipId) {
                            clip
                        } else {
                            clip.copy(
                                appliedEffects = clip.appliedEffects
                                    .filterNot { it.id == effectId }
                            )
                        }
                    }
                )
            }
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
        val safePosX = posX.takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f) ?: 0.5f

        val safePosY = posY.takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f) ?: 0.5f

        val safeScale = scale.takeIf { it.isFinite() }
            ?.coerceIn(0.1f, 5f) ?: 1f

        val safeRotation = rotationDegrees
            .takeIf { it.isFinite() } ?: 0f

        val safeOpacity = opacity.takeIf { it.isFinite() }
            ?.coerceIn(0f, 1f) ?: 1f

        val placement = StickerPlacement(
            id = UUID.randomUUID().toString(),
            stickerId = stickerId,
            startTimeOffsetMs = startTimeOffsetMs.coerceAtLeast(0L),
            durationMs = durationMs.coerceAtLeast(200L),
            posX = safePosX,
            posY = safePosY,
            scale = safeScale,
            rotationDegrees = safeRotation,
            opacity = safeOpacity,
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
        val updatedPlacements = state.stickerPlacements.map { item ->
            if (item.id != placementId) {
                item
            } else {
                item.copy(
                    posX = posX?.takeIf { it.isFinite() }
                        ?.coerceIn(0f, 1f) ?: item.posX,

                    posY = posY?.takeIf { it.isFinite() }
                        ?.coerceIn(0f, 1f) ?: item.posY,

                    scale = scale?.takeIf { it.isFinite() }
                        ?.coerceIn(0.1f, 5f) ?: item.scale,

                    rotationDegrees = rotationDegrees
                        ?.takeIf { it.isFinite() }
                        ?: item.rotationDegrees,

                    opacity = opacity?.takeIf { it.isFinite() }
                        ?.coerceIn(0f, 1f) ?: item.opacity
                )
            }
        }

        return state.copy(
            stickerPlacements = updatedPlacements
        )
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
