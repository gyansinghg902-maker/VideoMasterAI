
package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class EffectCategory {
    CINEMATIC,
    RETRO_VHS,
    GLITCH_CYBER,
    NEON_GLOW,
    LENS_OPTICS,
    PARTICLE_WEATHER,
    MOTION_BLUR,
    COLOR_GRADING,
    DISTORTION,
    LIGHT_LEAKS,
    FILM,
    OTHER
}

enum class StickerCategory {
    CAPTIONS_BADGES,
    ARROWS_POINTERS,
    SOCIAL_ICONS,
    CELEBRATION,
    EMOJI_REACTION,
    NEON_SHAPES,
    DECORATION,
    ANIMALS,
    OTHER
}

data class EffectItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: EffectCategory,
    val shaderKey: String,
    val defaultIntensity: Float = 1f,
    val isPro: Boolean = false
)

data class StickerItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: StickerCategory,
    val assetPath: String,
    val isAnimated: Boolean = false
)

data class StickerPlacement(
    val id: String = UUID.randomUUID().toString(),
    val stickerId: String,
    val startTimeOffsetMs: Long = 0L,
    val durationMs: Long = 2500L,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL
)
