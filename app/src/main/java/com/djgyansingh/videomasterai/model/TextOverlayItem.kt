
package com.djgyansingh.videomasterai.model

import java.util.UUID

data class TextOverlayItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "DJ GYAN",
    val x: Float = 0.5f,
    val y: Float = 0.8f,
    val fontSize: Float = 32f,
    val color: Long = 0xFFFFFFFF,
    val backgroundColor: Long = 0x00000000,
    val bold: Boolean = true,
    val italic: Boolean = false,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val startMs: Long = 0L,
    val endMs: Long = Long.MAX_VALUE,
    val fontFamily: String = "default",
    val alignment: String = "center"
) {
    val isValid: Boolean
        get() = text.isNotBlank() &&
            x.isFinite() &&
            y.isFinite() &&
            fontSize.isFinite() &&
            fontSize > 0f &&
            opacity.isFinite() &&
            endMs > startMs
}
