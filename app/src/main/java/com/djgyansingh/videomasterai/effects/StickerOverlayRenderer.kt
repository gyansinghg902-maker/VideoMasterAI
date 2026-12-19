
package com.djgyansingh.videomasterai.effects

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.djgyansingh.videomasterai.engine.KeyframeEngine
import com.djgyansingh.videomasterai.model.AnimatableProperty
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.StickerPlacement
import kotlin.math.max
import kotlin.math.min

data class StickerOverlayTransform(
    val xRatio: Float = 0.5f,
    val yRatio: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDegrees: Float = 0f,
    val alpha: Float = 1f
) {
    val isValid: Boolean
        get() = xRatio.isFinite() &&
            yRatio.isFinite() &&
            scale.isFinite() &&
            scale > 0f &&
            rotationDegrees.isFinite() &&
            alpha.isFinite() &&
            alpha in 0f..1f
}

class StickerOverlayRenderer(
    private val keyframeEngine: KeyframeEngine = KeyframeEngine()
) {

    fun isPlacementActiveAt(
        placement: StickerPlacement,
        timelineTimeMs: Long
    ): Boolean {
        val start = placement.startTimeOffsetMs.coerceAtLeast(0L)
        val duration = placement.durationMs.coerceAtLeast(1L)
        val end = if (Long.MAX_VALUE - start < duration) {
            Long.MAX_VALUE
        } else {
            start + duration
        }

        return timelineTimeMs >= start && timelineTimeMs < end
    }

    fun evaluatePlacementTransform(
        placement: StickerPlacement
    ): StickerOverlayTransform {

        return normalizeTransform(
            StickerOverlayTransform(
                xRatio = placement.posX,
                yRatio = placement.posY,
                scale = placement.scale,
                rotationDegrees = placement.rotationDegrees,
                alpha = placement.opacity
            )
        )
    }

    fun evaluateTransform(
        clip: Clip,
        clipLocalTimeMs: Long
    ): StickerOverlayTransform {

        val pip = clip.pipTransform

        val baseX = pip?.offsetX?.let {
            (it + 1f) * 0.5f
        } ?: 0.5f

        val baseY = pip?.offsetY?.let {
            (it + 1f) * 0.5f
        } ?: 0.5f

        val baseScale = pip?.scale ?: 1f
        val baseRotation = pip?.rotationDegrees ?: 0f
        val baseAlpha = pip?.alpha ?: 1f

        val safeTime = clipLocalTimeMs.coerceAtLeast(0L)

        val x = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_X,
            clipLocalTimeMs = safeTime,
            defaultValue = baseX
        )

        val y = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_Y,
            clipLocalTimeMs = safeTime,
            defaultValue = baseY
        )

        val scale = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_SCALE,
            clipLocalTimeMs = safeTime,
            defaultValue = baseScale
        )

        val rotation = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_ROTATION,
            clipLocalTimeMs = safeTime,
            defaultValue = baseRotation
        )

        val alpha = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.OPACITY,
            clipLocalTimeMs = safeTime,
            defaultValue = baseAlpha
        )

        return normalizeTransform(
            StickerOverlayTransform(
                xRatio = x,
                yRatio = y,
                scale = scale,
                rotationDegrees = rotation,
                alpha = alpha
            )
        )
    }

    private fun normalizeTransform(
        transform: StickerOverlayTransform
    ): StickerOverlayTransform {

        val x = transform.xRatio
            .takeIf { it.isFinite() } ?: 0.5f

        val y = transform.yRatio
            .takeIf { it.isFinite() } ?: 0.5f

        val scale = transform.scale
            .takeIf { it.isFinite() } ?: 1f

        val rotation = transform.rotationDegrees
            .takeIf { it.isFinite() } ?: 0f

        val alpha = transform.alpha
            .takeIf { it.isFinite() } ?: 1f

        return StickerOverlayTransform(
            xRatio = x.coerceIn(0.02f, 0.98f),
            yRatio = y.coerceIn(0.02f, 0.98f),
            scale = scale.coerceIn(0.1f, 5f),
            rotationDegrees = ((rotation % 360f) + 360f) % 360f,
            alpha = alpha.coerceIn(0f, 1f)
        )
    }

    fun drawSticker(
        canvas: Canvas,
        stickerBitmap: Bitmap?,
        frameWidth: Int,
        frameHeight: Int,
        transform: StickerOverlayTransform,
        baseSizeRatio: Float = 0.22f
    ) {

        if (stickerBitmap == null || stickerBitmap.isRecycled) return
        if (frameWidth <= 0 || frameHeight <= 0) return

        val safeTransform = normalizeTransform(transform)

        if (safeTransform.alpha <= 0f) return

        val safeBaseSize = baseSizeRatio
            .takeIf { it.isFinite() }
            ?.coerceIn(0.05f, 0.8f)
            ?: 0.22f

        val minDimension = min(
            frameWidth,
            frameHeight
        ).toFloat()

        val targetSize = max(
            24f,
            minDimension * safeBaseSize * safeTransform.scale
        )

        val bitmapWidth = stickerBitmap.width
        val bitmapHeight = stickerBitmap.height

        if (bitmapWidth <= 0 || bitmapHeight <= 0) return

        val aspect = bitmapWidth.toFloat() / bitmapHeight.toFloat()

        val drawWidth: Float
        val drawHeight: Float

        if (aspect >= 1f) {
            drawWidth = targetSize
            drawHeight = targetSize / aspect
        } else {
            drawWidth = targetSize * aspect
            drawHeight = targetSize
        }

        val centerX = frameWidth * safeTransform.xRatio
        val centerY = frameHeight * safeTransform.yRatio

        val paint = Paint(
            Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG
        ).apply {
            alpha = (safeTransform.alpha * 255f)
                .toInt()
                .coerceIn(0, 255)
        }

        val dstRect = RectF(
            -drawWidth / 2f,
            -drawHeight / 2f,
            drawWidth / 2f,
            drawHeight / 2f
        )

        val saveCount = canvas.save()

        try {
            canvas.translate(centerX, centerY)
            canvas.rotate(safeTransform.rotationDegrees)

            canvas.drawBitmap(
                stickerBitmap,
                null,
                dstRect,
                paint
            )
        } finally {
            canvas.restoreToCount(saveCount)
        }
    }
}
