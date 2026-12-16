package com.djgyansingh.videomasterai.model

import java.util.UUID

data class ColorGradingParams(
    val exposure: Float = 0f,      // -2.0f to +2.0f
    val contrast: Float = 1f,      // 0.0f to 2.0f
    val saturation: Float = 1f,    // 0.0f to 2.0f
    val temperature: Float = 0f,   // -1.0f (cool) to +1.0f (warm)
    val tint: Float = 0f,          // -1.0f to +1.0f
    val highlights: Float = 0f,    // -1.0f to +1.0f
    val shadows: Float = 0f,       // -1.0f to +1.0f
    val vignette: Float = 0f,      // 0.0f to 1.0f
    val lutName: String? = null
)

enum class EffectCategory(val label: String) {
    CINEMATIC("Cinematic"),
    RETRO_VHS("Retro & VHS"),
    GLITCH_CYBER("Glitch & Cyber"),
    NEON_GLOW("Neon & Glow"),
    LENS_OPTICS("Lens & Optics"),
    PARTICLE_WEATHER("Particle & Weather"),
    MOTION_BLUR("Motion & Shake")
}

data class EffectItem(
    val id: String,
    val name: String,
    val category: EffectCategory,
    val shaderKey: String,
    val defaultIntensity: Float = 0.75f,
    val isPro: Boolean = false
)

enum class StickerCategory(val label: String) {
    EMOJI_REACTION("Emoji & Reaction"),
    ARROWS_POINTERS("Arrows & Pointers"),
    CAPTIONS_BADGES("Captions & Badges"),
    SOCIAL_ICONS("Social & Subscribe"),
    NEON_SHAPES("Neon & Shapes"),
    CELEBRATION("Celebration & Sparkles")
}

data class StickerItem(
    val id: String,
    val name: String,
    val category: StickerCategory,
    val assetPath: String,
    val isAnimated: Boolean = false
)

data class StickerPlacement(
    val id: String = UUID.randomUUID().toString(),
    val stickerId: String,
    val startTimeOffsetMs: Long,
    val durationMs: Long,
    val posX: Float = 0.5f,
    val posY: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL
)
