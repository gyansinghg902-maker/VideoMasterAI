
package com.djgyansingh.videomasterai.model

data class TransitionConfig(
    val type: TransitionType = TransitionType.CUT,
    val durationMs: Long = 400L,
    val intensity: Float = 1f,
    val snapToBeat: Boolean = false
) {
    val isValid: Boolean
        get() = durationMs >= 0L &&
            intensity.isFinite() &&
            intensity in 0f..2f
}
