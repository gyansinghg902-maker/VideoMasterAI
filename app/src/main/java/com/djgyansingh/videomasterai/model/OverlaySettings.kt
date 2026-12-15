
package com.djgyansingh.videomasterai.model

data class OverlaySettings(
    val alpha: Float = 1f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val backgroundColor: Int = android.graphics.Color.TRANSPARENT,
    val overlayFrameWidth: Int = 0,
    val overlayFrameHeight: Int = 0,
    val overlayOffsetX: Float = 0f,
    val overlayOffsetY: Float = 0f
)
