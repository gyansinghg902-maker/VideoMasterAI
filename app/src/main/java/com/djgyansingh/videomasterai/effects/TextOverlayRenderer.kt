package com.djgyansingh.videomasterai.effects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.djgyansingh.videomasterai.engine.KeyframeEngine
import com.djgyansingh.videomasterai.model.AnimatableProperty
import com.djgyansingh.videomasterai.model.Clip
import kotlin.math.max

data class TextOverlayStyle(
    val text: String = "",
    val textColor: Int = Color.WHITE,
    val backgroundColor: Int = Color.argb(145, 24, 14, 42),
    val strokeColor: Int = Color.argb(220, 0, 0, 0),
    val strokeWidthPx: Float = 4f,
    val textSizePx: Float = 56f,
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.78f,
    val alpha: Float = 1.0f,
    val isBold: Boolean = true
)

class TextOverlayRenderer(
    private val keyframeEngine: KeyframeEngine = KeyframeEngine()
) {

    fun resolveStyleForClip(
        clip: Clip,
        clipLocalTimeMs: Long = 0L
    ): TextOverlayStyle {
        val labelText = clip.label.ifBlank { "Text Layer" }
        val baseX = clip.pipTransform?.offsetX?.let { ((it + 1f) * 0.5f) } ?: clip.posX
        val baseY = clip.pipTransform?.offsetY?.let { ((it + 1f) * 0.5f) } ?: clip.posY
        val baseScale = clip.pipTransform?.scale ?: clip.scale
        val baseAlpha = clip.pipTransform?.alpha ?: clip.opacity

        val evaluatedX = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.POS_X,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseX
        )
        val evaluatedY = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.POS_Y,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseY
        )
        val evaluatedScale = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.SCALE,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseScale
        ).coerceIn(0.25f, 3.0f)
        val evaluatedAlpha = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.OPACITY,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseAlpha
        ).coerceIn(0f, 1f)

        return TextOverlayStyle(
            text = labelText,
            textColor = Color.WHITE,
            backgroundColor = Color.argb(145, 24, 14, 42),
            strokeColor = Color.argb(220, 0, 0, 0),
            strokeWidthPx = (4f * evaluatedScale).coerceIn(1f, 14f),
            textSizePx = (56f * evaluatedScale).coerceIn(18f, 180f),
            xRatio = evaluatedX.coerceIn(0.05f, 0.95f),
            yRatio = evaluatedY.coerceIn(0.05f, 0.95f),
            alpha = evaluatedAlpha,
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
        val typeface = Typeface.create(
            Typeface.SANS_SERIF,
            if (style.isBold) Typeface.BOLD else Typeface.NORMAL
        )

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
            this.style = Paint.Style.STROKE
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
