
package com.djgyansingh.videomasterai.model

import android.net.Uri
import java.util.UUID

data class PipLayerItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri = Uri.EMPTY,
    val uriString: String = "",
    val title: String = "PIP Layer",
    val durationMs: Long = 10_000L,
    val positionMs: Long = 0L,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val width: Float = 0.35f,
    val height: Float = 0.35f,
    val rotationDeg: Float = 0f,
    val cornerRadius: Float = 0f,
    val opacity: Float = 1f,
    val scale: Float = 1f,
    val isMuted: Boolean = false
) {
    val timelineDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(0L)

    val isValid: Boolean
        get() = uri != Uri.EMPTY &&
            durationMs > 0L &&
            trimStartMs >= 0L &&
            trimEndMs > trimStartMs &&
            trimEndMs <= durationMs &&
            x.isFinite() &&
            y.isFinite() &&
            width.isFinite() &&
            height.isFinite() &&
            opacity.isFinite()
}
