
package com.djgyansingh.videomasterai.model

data class PipTransform(
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val alpha: Float = 1f,
    val cornerRadiusPx: Float = 0f
) {
    val isValid: Boolean
        get() = offsetX.isFinite() &&
            offsetY.isFinite() &&
            scale.isFinite() &&
            scale > 0f &&
            rotationDegrees.isFinite() &&
            alpha.isFinite() &&
            alpha in 0f..1f &&
            cornerRadiusPx.isFinite() &&
            cornerRadiusPx >= 0f
}
