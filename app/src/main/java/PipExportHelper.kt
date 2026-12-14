
package com.djgyansingh.videomasterai.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import androidx.media3.common.Effect
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.StaticOverlaySettings

object PipExportHelper {

    fun createPipEffect(
        context: Context,
        uri: Uri,
        x: Float = 0.5f,
        y: Float = 0.5f,
        scale: Float = 0.35f,
        opacity: Float = 1f
    ): Effect {
        val bitmap = context.contentResolver.openInputStream(uri).use { stream ->
            requireNotNull(stream) { "PIP image could not be opened" }
            BitmapFactory.decodeStream(stream)
                ?: throw IllegalArgumentException("Invalid PIP image")
        }

        val safeScale = scale.coerceIn(0.05f, 1f)
        val safeOpacity = opacity.coerceIn(0f, 1f)

        val settings = StaticOverlaySettings.Builder()
            .setBackgroundFrameAnchor(
                (x.coerceIn(0f, 1f) - 0.5f) * 2f,
                (0.5f - y.coerceIn(0f, 1f)) * 2f
            )
            .setOverlayFrameAnchor(0f, 0f)
            .setScale(safeScale, safeScale)
            .setAlphaScale(safeOpacity)
            .build()

        val overlay = object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                return bitmap
            }

            override fun getOverlaySettings(
                presentationTimeUs: Long
            ): androidx.media3.effect.OverlaySettings {
                return settings
            }
        }

        return OverlayEffect(listOf(overlay))
    }
}
