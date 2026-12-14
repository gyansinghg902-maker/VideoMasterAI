package com.djgyansingh.videomasterai.editor

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect

object PipExportHelper {

    @OptIn(UnstableApi::class)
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

        val settings = OverlaySettings.Builder()
            .setOverlayFrameAnchor(
                ((x.coerceIn(0f, 1f) - 0.5f) * 2f).coerceIn(-1f, 1f),
                ((0.5f - y.coerceIn(0f, 1f)) * 2f).coerceIn(-1f, 1f)
            )
            .setScale(safeScale, safeScale)
            .setAlphaScale(safeOpacity)
            .build()

        val overlay = object : BitmapOverlay() {
            override fun getBitmap(presentationTimeUs: Long): Bitmap {
                return bitmap
            }

            override fun getOverlaySettings(
                presentationTimeUs: Long
            ): OverlaySettings {
                return settings
            }
        }

        return OverlayEffect(listOf(overlay))
    }
}
