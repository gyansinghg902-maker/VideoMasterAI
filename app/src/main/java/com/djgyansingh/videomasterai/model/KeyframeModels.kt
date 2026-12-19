
package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class AnimatableProperty {
    POSITION_X,
    POSITION_Y,
    POS_X,
    POS_Y,
    SCALE,
    SCALE_X,
    SCALE_Y,
    ROTATION_DEGREES,
    OPACITY,
    VOLUME,
    PIP_X,
    PIP_Y,
    PIP_SCALE,
    PIP_ROTATION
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
    val interpolation: InterpolationType =
        InterpolationType.EASE_IN_OUT
) {
    val isValid: Boolean
        get() = id.isNotBlank() &&
            timeOffsetMs >= 0L &&
            value.isFinite()
}

data class KeyframeTrack(
    val property: AnimatableProperty,
    val keyframes: List<Keyframe> = emptyList()
) {
    fun sortedKeyframes(): List<Keyframe> =
        keyframes
            .filter { it.property == property && it.isValid }
            .sortedBy { it.timeOffsetMs }
}
