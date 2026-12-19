
package com.djgyansingh.videomasterai.model

data class MaskConfig(
    val enabled: Boolean = false,
    val shape: MaskShapeType = MaskShapeType.NONE,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 1f,
    val height: Float = 1f,
    val rotationDeg: Float = 0f,
    val feather: Float = 0f,
    val invert: Boolean = false
) {
    val isValid: Boolean
        get() = centerX.isFinite() &&
            centerY.isFinite() &&
            width.isFinite() &&
            height.isFinite() &&
            rotationDeg.isFinite() &&
            feather.isFinite()
}
