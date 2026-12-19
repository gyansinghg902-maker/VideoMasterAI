
package com.djgyansingh.videomasterai.model

enum class EffectCategory {
    CINEMATIC,
    RETRO_VHS,
    GLITCH_CYBER,
    NEON_GLOW,
    LENS_OPTICS,
    PARTICLE_WEATHER,
    MOTION_BLUR,
    COLOR_GRADING,
    LIGHT_LEAKS,
    DISTORTION,
    BLUR,
    VINTAGE,
    BASIC
}

data class EffectItem(
    val id: String,
    val name: String,
    val category: EffectCategory,
    val shaderKey: String,
    val defaultIntensity: Float = 1f,
    val isPremium: Boolean = false
)

enum class StickerCategory {
    CAPTIONS_BADGES,
    ARROWS_POINTERS,
    SOCIAL_ICONS,
    CELEBRATION,
    EMOJI_REACTION,
    NEON_SHAPES,
    ANIMATED,
    DECORATIVE,
    BASIC
}

data class StickerItem(
    val id: String,
    val name: String,
    val category: StickerCategory,
    val assetPath: String,
    val isPremium: Boolean = false
)

enum class BlendMode {
    NORMAL,
    MULTIPLY,
    SCREEN,
    OVERLAY,
    ADD,
    DARKEN,
    LIGHTEN,
    SOFT_LIGHT,
    HARD_LIGHT
}

data class StickerPlacement(
    val id: String,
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
