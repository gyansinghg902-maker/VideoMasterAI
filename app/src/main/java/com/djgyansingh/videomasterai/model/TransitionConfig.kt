
package com.djgyansingh.videomasterai.model

import java.util.UUID

data class TransitionConfig(
    val id: String = UUID.randomUUID().toString(),
    val type: TransitionType = TransitionType.CUT,
    val durationMs: Long = type.defaultDurationMs,
    val intensity: Float = 1f,
    val snapToBeat: Boolean = false
) {
    val isValid: Boolean
        get() = durationMs >= 0L &&
            intensity.isFinite() &&
            intensity in 0f..2f
}
