
package com.djgyansingh.videomasterai.effects

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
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
    val alpha: Float = 1f,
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

        val pip = clip.pipTransform

        val baseX = (
            pip?.offsetX?.let { (it + 1f) * 0.5f }
                ?: clip.posX
            ).safeFloat(0.5f).coerceIn(0f, 1f)

        val baseY = (
            pip?.offsetY?.let { (it + 1f) * 0.5f }
                ?: clip.posY
            ).safeFloat(0.78f).coerceIn(0f, 1f)

        val baseScale = (
            pip?.scale ?: clip.scale
            ).safeFloat(1f).coerceIn(0.25f, 3f)

        val baseAlpha = (
            pip?.alpha ?: clip.opacity
            ).safeFloat(1f).coerceIn(0f, 1f)

        val evaluatedX = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.POS_X,
            clipLocalTimeMs = clipLocalTimeMs.coerceAtLeast(0L),
            defaultValue = baseX
        ).safeFloat(baseX)

        val evaluatedY = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.POS_Y,
            clipLocalTimeMs = clipLocalTimeMs.coerceAtLeast(0L),
            defaultValue = baseY
        ).safeFloat(baseY)

        val evaluatedScale = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.SCALE,
            clipLocalTimeMs = clipLocalTimeMs.coerceAtLeast(0L),
            defaultValue = baseScale
        ).safeFloat(baseScale).coerceIn(0.25f, 3f)

        val evaluatedAlpha = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.OPACITY,
            clipLocalTimeMs = clipLocalTimeMs.coerceAtLeast(0L),
            defaultValue = baseAlpha
        ).safeFloat(baseAlpha).coerceIn(0f, 1f)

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
        if (
            style.text.isBlank() ||
            frameWidth <= 0 ||
            frameHeight <= 0
        ) return

        val safeAlpha = style.alpha.safeFloat(1f).coerceIn(0f, 1f)
        if (safeAlpha <= 0f) return

        val maxWidth = max(1, (frameWidth * 0.86f).toInt())

        val safeTextSize = style.textSizePx
            .safeFloat(56f)
            .coerceIn(18f, 180f)

        val safeStrokeWidth = style.strokeWidthPx
            .safeFloat(4f)
            .coerceIn(0f, 20f)

        val typeface = Typeface.create(
            Typeface.SANS_SERIF,
            if (style.isBold) Typeface.BOLD else Typeface.NORMAL
        )

        val alphaValue = (255f * safeAlpha)
            .toInt()
            .coerceIn(0, 255)

        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = safeTextSize
            color = style.textColor
            alpha = alphaValue
        }

        val strokePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = safeTextSize
            color = style.strokeColor
            this.style = Paint.Style.STROKE
            strokeWidth = safeStrokeWidth
            strokeJoin = Paint.Join.ROUND
            alpha = alphaValue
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

        if (layout.height <= 0 || layout.width <= 0) return

        val centerX = frameWidth *
            style.xRatio.safeFloat(0.5f).coerceIn(0.05f, 0.95f)

        val centerY = frameHeight *
            style.yRatio.safeFloat(0.78f).coerceIn(0.05f, 0.95f)

        val left = centerX - layout.width / 2f
        val top = centerY - layout.height / 2f

        val paddingH = 18f
        val paddingV = 10f
        val cornerRadius = 16f

        val backgroundPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = style.backgroundColor
            alpha = (
                Color.alpha(style.backgroundColor) * safeAlpha
            ).toInt().coerceIn(0, 255)
        }

        val backgroundRect = RectF(
            left - paddingH,
            top - paddingV,
            left + layout.width + paddingH,
            top + layout.height + paddingV
        )

        canvas.drawRoundRect(
            backgroundRect,
            cornerRadius,
            cornerRadius,
            backgroundPaint
        )

        val saveCount = canvas.save()

        try {
            canvas.translate(left, top)

            // Draw outline first, then fill text.
            if (safeStrokeWidth > 0f) {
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
            }

            layout.draw(canvas)

        } finally {
            canvas.restoreToCount(saveCount)
        }
    }

    private fun Float.safeFloat(fallback: Float): Float {
        return if (isFinite()) this else fallback
    }
}
