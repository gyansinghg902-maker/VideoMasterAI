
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
    LIGHT_LEAKS,
    DISTORTION,
    BLUR,
    VINTAGE,
    BASIC,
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
    DECORATIVE,
    ANIMALS,
    BASIC,
    OTHER
}

data class EffectItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: EffectCategory,
    val shaderKey: String,
    val defaultIntensity: Float = 1f,
    val isPremium: Boolean = false,
    val isPro: Boolean = false
) {
    val isValid: Boolean
        get() = id.isNotBlank() &&
            name.isNotBlank() &&
            shaderKey.isNotBlank() &&
            defaultIntensity.isFinite() &&
            defaultIntensity in 0f..1f
}

data class StickerItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: StickerCategory,
    val assetPath: String,
    val isPremium: Boolean = false,
    val isAnimated: Boolean = false
) {
    val isValid: Boolean
        get() = id.isNotBlank() &&
            name.isNotBlank() &&
            assetPath.isNotBlank()
}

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
) {
    val isValid: Boolean
        get() = id.isNotBlank() &&
            stickerId.isNotBlank() &&
            startTimeOffsetMs >= 0L &&
            durationMs >= 200L &&
            posX.isFinite() &&
            posX in 0f..1f &&
            posY.isFinite() &&
            posY in 0f..1f &&
            scale.isFinite() &&
            scale in 0.1f..5f &&
            rotationDegrees.isFinite() &&
            opacity.isFinite() &&
            opacity in 0f..1f
}
