
package com.djgyansingh.videomasterai.model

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
    val normalizedPosition: Float,
    val speedMultiplier: Float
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
