package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class AnimatableProperty {
    POSITION_X,
    POSITION_Y,
    SCALE_X,
    SCALE_Y,
    ROTATION_DEGREES,
    OPACITY,
    VOLUME
}

enum class InterpolationType {
    LINEAR,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT
}

data class Keyframe(
    val id: String = UUID.randomUUID().toString(),
    val property: AnimatableProperty,
    val timeOffsetMs: Long,
    val value: Float,
    val interpolation: InterpolationType = InterpolationType.EASE_IN_OUT
)

data class KeyframeTrack(
    val property: AnimatableProperty,
    val keyframes: List<Keyframe> = emptyList()
) {
    fun sortedKeyframes(): List<Keyframe> =
        keyframes.sortedBy { it.timeOffsetMs }
}
