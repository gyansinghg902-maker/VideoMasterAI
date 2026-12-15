package com.djgyansingh.videomasterai.effects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.djgyansingh.videomasterai.model.Clip
import kotlin.math.max

data class TextOverlayStyle(
    val text: String = "",
    val textColor: Int = Color.WHITE,
    val backgroundColor: Int = Color.argb(140, 20, 12, 36),
    val strokeColor: Int = Color.BLACK,
    val strokeWidthPx: Float = 4f,
    val textSizePx: Float = 54f,
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.8f,
    val alpha: Float = 1.0f,
    val isBold: Boolean = true
)

class TextOverlayRenderer {

    fun resolveStyleForClip(clip: Clip): TextOverlayStyle {
        val labelText = clip.label.ifBlank { "Text Layer" }
        return TextOverlayStyle(
            text = labelText,
            textColor = Color.WHITE,
            backgroundColor = Color.argb(145, 24, 14, 42),
            strokeColor = Color.argb(220, 0, 0, 0),
            strokeWidthPx = 4f,
            textSizePx = 56f,
            xRatio = 0.5f,
            yRatio = 0.78f,
            alpha = 1.0f,
            isBold = true
        )
    }

    fun drawTextOverlay(
        canvas: Canvas,
        frameWidth: Int,
        frameHeight: Int,
        style: TextOverlayStyle
    ) {
        if (style.text.isBlank() || frameWidth <= 0 || frameHeight <= 0) return

        val safeAlpha = style.alpha.coerceIn(0f, 1f)
        if (safeAlpha <= 0f) return

        val maxWidth = max(120, (frameWidth * 0.86f).toInt())
        val typeface = Typeface.create(Typeface.SANS_SERIF, if (style.isBold) Typeface.BOLD else Typeface.NORMAL)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = style.textSizePx
            color = style.textColor
            alpha = (255 * safeAlpha).toInt().coerceIn(0, 255)
        }

        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = style.textSizePx
            color = style.strokeColor
            style = Paint.Style.STROKE
            strokeWidth = style.strokeWidthPx
            alpha = (255 * safeAlpha).toInt().coerceIn(0, 255)
        }

        val layout = StaticLayout.Builder.obtain(
            style.text,
            0,
            style.text.length,
            fillPaint,
            maxWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()

        val centerX = frameWidth * style.xRatio.coerceIn(0.05f, 0.95f)
        val centerY = frameHeight * style.yRatio.coerceIn(0.05f, 0.95f)
        val left = centerX - layout.width / 2f
        val top = centerY - layout.height / 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.backgroundColor
            alpha = ((Color.alpha(style.backgroundColor) / 255f) * 255f * safeAlpha)
                .toInt()
                .coerceIn(0, 255)
        }

        val padH = 18f
        val padV = 10f
        canvas.drawRoundRect(
            left - padH,
            top - padV,
            left + layout.width + padH,
            top + layout.height + padV,
            16f,
            16f,
            bgPaint
        )

        canvas.save()
        canvas.translate(left, top)

        val strokeLayout = StaticLayout.Builder.obtain(
            style.text,
            0,
            style.text.length,
            strokePaint,
            maxWidth
        )
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(0f, 1.15f)
            .setIncludePad(false)
            .build()

        strokeLayout.draw(canvas)
        layout.draw(canvas)
        canvas.restore()
    }
}
