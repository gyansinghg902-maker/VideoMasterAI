
package com.djgyansingh.videomasterai.model

enum class TransitionType(
    val category: TransitionCategory,
    val displayName: String,
    val defaultDurationMs: Long
) {
    CUT(TransitionCategory.BASIC, "Cut", 0L),
    FADE(TransitionCategory.BASIC, "Fade", 400L),
    FADE_BLACK(TransitionCategory.BASIC, "Fade Black", 400L),
    FADE_WHITE(TransitionCategory.BASIC, "Fade White", 400L),

    DISSOLVE(TransitionCategory.DISSOLVE, "Dissolve", 400L),
    CROSS_DISSOLVE(TransitionCategory.DISSOLVE, "Cross Dissolve", 450L),
    DIP_TO_COLOR(TransitionCategory.DISSOLVE, "Dip to Color", 450L),

    ZOOM_IN(TransitionCategory.ZOOM, "Zoom In", 350L),
    ZOOM_OUT(TransitionCategory.ZOOM, "Zoom Out", 350L),
    WARP_ZOOM(TransitionCategory.ZOOM, "Warp Zoom", 450L),

    SLIDE_LEFT(TransitionCategory.SLIDE, "Slide Left", 300L),
    SLIDE_RIGHT(TransitionCategory.SLIDE, "Slide Right", 300L),
    SLIDE_UP(TransitionCategory.SLIDE, "Slide Up", 300L),
    SLIDE_DOWN(TransitionCategory.SLIDE, "Slide Down", 300L),

    WIPE_LEFT(TransitionCategory.WIPE, "Wipe Left", 300L),
    WIPE_RIGHT(TransitionCategory.WIPE, "Wipe Right", 300L),

    GLITCH(TransitionCategory.GLITCH, "Glitch", 250L),
    RGB_SPLIT(TransitionCategory.GLITCH, "RGB Split", 450L),
    DIGITAL_NOISE(TransitionCategory.GLITCH, "Digital Noise", 450L),

    FLASH(TransitionCategory.FLASH, "Flash", 250L),
    FLASH_IN(TransitionCategory.FLASH, "Flash In", 450L),
    PURPLE_FLASH(TransitionCategory.FLASH, "Purple Flash", 450L),
    STROBE_FLASH(TransitionCategory.FLASH, "Strobe Flash", 450L),

    SPIN_CW(TransitionCategory.SPIN, "Spin Clockwise", 450L),
    SPIN_CCW(TransitionCategory.SPIN, "Spin Counter-Clockwise", 450L),

    MOTION_BLUR(TransitionCategory.BLUR, "Motion Blur", 450L),
    RADIAL_BLUR(TransitionCategory.BLUR, "Radial Blur", 450L),

    LIGHT_LEAK_WARM(TransitionCategory.LIGHT_LEAK, "Warm Light Leak", 450L),
    LIGHT_LEAK_COOL(TransitionCategory.LIGHT_LEAK, "Cool Light Leak", 450L),

    FILM_ROLL_VERTICAL(TransitionCategory.FILM_ROLL, "Film Roll Vertical", 450L),
    FILM_ROLL_HORIZONTAL(TransitionCategory.FILM_ROLL, "Film Roll Horizontal", 450L),

    SPLIT_HORIZONTAL(TransitionCategory.SPLIT_SCREEN, "Split Horizontal", 450L),
    SPLIT_VERTICAL(TransitionCategory.SPLIT_SCREEN, "Split Vertical", 450L),

    CUBE_ROTATE(TransitionCategory.THREE_D, "Cube Rotate", 450L),
    FLIP_CARD(TransitionCategory.THREE_D, "Flip Card", 450L),

    SHUTTER_HORIZONTAL(TransitionCategory.SHUTTER, "Shutter Horizontal", 450L),
    SHUTTER_VERTICAL(TransitionCategory.SHUTTER, "Shutter Vertical", 450L),

    RIPPLE_WAVE(TransitionCategory.DISTORTION, "Ripple Wave", 450L),
    LENS_BEND(TransitionCategory.DISTORTION, "Lens Bend", 450L)
}
