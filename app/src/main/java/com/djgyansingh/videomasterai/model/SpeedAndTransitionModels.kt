package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class SpeedCurveType(val displayName: String) {
    NORMAL("Normal"),
    CUSTOM("Custom Curve"),
    MONTAGE("Montage"),
    HERO("Hero"),
    BULLET("Bullet"),
    JUMP_CUT("Jump Cut"),
    FLASH_IN("Flash In")
}

data class SpeedPoint(
    val normalizedPosition: Float, // 0.0f to 1.0f across clip
    val speedMultiplier: Float     // e.g., 0.25f (slow-mo) to 4.0f (fast)
)

enum class TransitionCategory(val label: String) {
    BASIC("Basic"),
    DISSOLVE("Dissolve"),
    ZOOM("Zoom"),
    SLIDE("Slide"),
    WIPE("Wipe"),
    GLITCH("Glitch"),
    FLASH("Flash"),
    SPIN("Spin"),
    BLUR("Blur"),
    LIGHT_LEAK("Light Leak"),
    FILM_ROLL("Film Roll"),
    SPLIT_SCREEN("Split Screen"),
    THREE_D("3D"),
    SHUTTER("Shutter"),
    DISTORTION("Distortion")
}

enum class TransitionType(
    val category: TransitionCategory,
    val displayName: String,
    val defaultDurationMs: Long = 450L
) {
    CUT(TransitionCategory.BASIC, "Cut", 0L),
    FADE_BLACK(TransitionCategory.BASIC, "Fade Black"),
    FADE_WHITE(TransitionCategory.BASIC, "Fade White"),

    DISSOLVE(TransitionCategory.DISSOLVE, "Dissolve"),
    CROSS_DISSOLVE(TransitionCategory.DISSOLVE, "Cross Dissolve"),
    DIP_TO_COLOR(TransitionCategory.DISSOLVE, "Dip to Color"),

    ZOOM_IN(TransitionCategory.ZOOM, "Zoom In"),
    ZOOM_OUT(TransitionCategory.ZOOM, "Zoom Out"),
    WARP_ZOOM(TransitionCategory.ZOOM, "Warp Zoom"),

    SLIDE_LEFT(TransitionCategory.SLIDE, "Slide Left"),
    SLIDE_RIGHT(TransitionCategory.SLIDE, "Slide Right"),
    SLIDE_UP(TransitionCategory.SLIDE, "Slide Up"),
    SLIDE_DOWN(TransitionCategory.SLIDE, "Slide Down"),

    WIPE_LEFT(TransitionCategory.WIPE, "Wipe Left"),
    WIPE_RIGHT(TransitionCategory.WIPE, "Wipe Right"),

    GLITCH(TransitionCategory.GLITCH, "Glitch"),
    RGB_SPLIT(TransitionCategory.GLITCH, "RGB Split"),
    DIGITAL_NOISE(TransitionCategory.GLITCH, "Digital Noise"),

    FLASH_IN(TransitionCategory.FLASH, "Flash In"),
    PURPLE_FLASH(TransitionCategory.FLASH, "Purple Flash"),
    STROBE_FLASH(TransitionCategory.FLASH, "Strobe Flash"),

    SPIN_CW(TransitionCategory.SPIN, "Spin Clockwise"),
    SPIN_CCW(TransitionCategory.SPIN, "Spin Counter-Clockwise"),

    MOTION_BLUR(TransitionCategory.BLUR, "Motion Blur"),
    RADIAL_BLUR(TransitionCategory.BLUR, "Radial Blur"),

    LIGHT_LEAK_WARM(TransitionCategory.LIGHT_LEAK, "Warm Light Leak"),
    LIGHT_LEAK_COOL(TransitionCategory.LIGHT_LEAK, "Cool Light Leak"),

    FILM_ROLL_VERTICAL(TransitionCategory.FILM_ROLL, "Film Roll Vertical"),
    FILM_ROLL_HORIZONTAL(TransitionCategory.FILM_ROLL, "Film Roll Horizontal"),

    SPLIT_HORIZONTAL(TransitionCategory.SPLIT_SCREEN, "Split Horizontal"),
    SPLIT_VERTICAL(TransitionCategory.SPLIT_SCREEN, "Split Vertical"),

    CUBE_ROTATE(TransitionCategory.THREE_D, "Cube Rotate"),
    FLIP_CARD(TransitionCategory.THREE_D, "Flip Card"),

    SHUTTER_HORIZONTAL(TransitionCategory.SHUTTER, "Shutter Horizontal"),
    SHUTTER_VERTICAL(TransitionCategory.SHUTTER, "Shutter Vertical"),

    RIPPLE_WAVE(TransitionCategory.DISTORTION, "Ripple Wave"),
    LENS_BEND(TransitionCategory.DISTORTION, "Lens Bend")
}

data class TransitionConfig(
    val id: String = UUID.randomUUID().toString(),
    val type: TransitionType = TransitionType.DISSOLVE,
    val durationMs: Long = type.defaultDurationMs,
    val intensity: Float = 1f,
    val snapToBeat: Boolean = false
)
