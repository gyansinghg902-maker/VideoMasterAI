
package com.djgyansingh.videomasterai.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.common.OverlaySettings
import androidx.media3.effect.StaticOverlaySettings
import androidx.media3.effect.TextureOverlay

object TextBurnEffect {

    fun createTextBitmap(
        text: String,
        widthPx: Int = 1080,
        heightPx: Int = 240
    ): Bitmap {

        val safeWidth = widthPx.coerceAtLeast(1)
        val safeHeight = heightPx.coerceAtLeast(1)
        val safeText = text.take(80)

        val bitmap = Bitmap.createBitmap(
            safeWidth,
            safeHeight,
            Bitmap.Config.ARGB_8888
        )

        val canvas = Canvas(bitmap)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 0, 0, 0)
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 54f
            typeface = Typeface.create(
                Typeface.DEFAULT,
                Typeface.BOLD
            )
            textAlign = Paint.Align.CENTER
            setShadowLayer(8f, 0f, 3f, Color.BLACK)
        }

        val textWidth = textPaint.measureText(safeText)
            .coerceAtMost((safeWidth - 80f).coerceAtLeast(1f))

        val boxLeft = ((safeWidth - textWidth) / 2f) - 24f
        val boxRight = ((safeWidth + textWidth) / 2f) + 24f
        val boxTop = (safeHeight / 2f) - 52f
        val boxBottom = (safeHeight / 2f) + 46f

        canvas.drawRoundRect(
            RectF(boxLeft, boxTop, boxRight, boxBottom),
            18f,
            18f,
            bgPaint
        )

        val fm = textPaint.fontMetrics
        val textY = (safeHeight / 2f) -
            ((fm.ascent + fm.descent) / 2f)

        canvas.drawText(
            safeText,
            safeWidth / 2f,
            textY,
            textPaint
        )

        return bitmap
    }

    @OptIn(UnstableApi::class)
    fun buildOverlayEffect(
        overlayText: String,
        normalizedX: Float = 0f,
        normalizedY: Float = 0f
    ): OverlayEffect? {

        if (overlayText.isBlank()) return null

        val bitmap = createTextBitmap(overlayText)

        val overlay: TextureOverlay = object : BitmapOverlay() {

            override fun getBitmap(
                presentationTimeUs: Long
            ): Bitmap = bitmap

            override fun getOverlaySettings(
                presentationTimeUs: Long
            ): OverlaySettings {

                return StaticOverlaySettings.Builder()
                    .setOverlayFrameAnchor(
                        normalizedX.coerceIn(-0.8f, 0.8f),
                        normalizedY.coerceIn(-0.8f, 0.8f)
                    )
                    .setScale(0.75f, 0.2f)
                    .build()
            }
        }

        return OverlayEffect(listOf(overlay))
    }
}
