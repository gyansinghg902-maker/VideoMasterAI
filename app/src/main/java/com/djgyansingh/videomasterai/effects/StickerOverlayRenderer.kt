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
    val scale: Float = 1.0f,
    val rotationDegrees: Float = 0.0f,
    val alpha: Float = 1.0f
)

class StickerOverlayRenderer(
    private val keyframeEngine: KeyframeEngine = KeyframeEngine()
) {

    fun isPlacementActiveAt(placement: StickerPlacement, timelineTimeMs: Long): Boolean {
        val start = placement.startTimeOffsetMs.coerceAtLeast(0L)
        val end = start + placement.durationMs.coerceAtLeast(1L)
        return timelineTimeMs in start until end
    }

    fun evaluatePlacementTransform(placement: StickerPlacement): StickerOverlayTransform {
        return StickerOverlayTransform(
            xRatio = max(0.02f, min(0.98f, placement.posX)),
            yRatio = max(0.02f, min(0.98f, placement.posY)),
            scale = placement.scale.coerceIn(0.1f, 5.0f),
            rotationDegrees = ((placement.rotationDegrees % 360f) + 360f) % 360f,
            alpha = placement.opacity.coerceIn(0f, 1f)
        )
    }

    fun evaluateTransform(
        clip: Clip,
        clipLocalTimeMs: Long
    ): StickerOverlayTransform {
        val baseX = clip.pipTransform?.offsetX?.let { (it + 1f) * 0.5f } ?: 0.5f
        val baseY = clip.pipTransform?.offsetY?.let { (it + 1f) * 0.5f } ?: 0.5f
        val baseScale = clip.pipTransform?.scale ?: 1.0f
        val baseRotation = clip.pipTransform?.rotationDegrees ?: 0.0f
        val baseAlpha = clip.pipTransform?.alpha ?: 1.0f

        val x = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_X,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseX
        )

        val y = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_Y,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseY
        )

        val scale = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_SCALE,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseScale
        )

        val rotation = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.PIP_ROTATION,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseRotation
        )

        val alpha = keyframeEngine.evaluateValue(
            clip = clip,
            property = AnimatableProperty.OPACITY,
            clipLocalTimeMs = clipLocalTimeMs,
            defaultValue = baseAlpha
        )

        return StickerOverlayTransform(
            xRatio = max(0.02f, min(0.98f, x)),
            yRatio = max(0.02f, min(0.98f, y)),
            scale = scale.coerceIn(0.1f, 4.0f),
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
        if (frameWidth <= 0 || frameHeight <= 0 || transform.alpha <= 0f) return

        val minDimension = min(frameWidth, frameHeight).toFloat()
        val targetSize = max(24f, minDimension * baseSizeRatio.coerceIn(0.05f, 0.8f) * transform.scale)

        val aspect = if (stickerBitmap.height > 0) {
            stickerBitmap.width.toFloat() / stickerBitmap.height.toFloat()
        } else {
            1f
        }

        val drawWidth = if (aspect >= 1f) targetSize else targetSize * aspect
        val drawHeight = if (aspect >= 1f) targetSize / aspect else targetSize

        val centerX = frameWidth * transform.xRatio
        val centerY = frameHeight * transform.yRatio

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (transform.alpha * 255f).toInt().coerceIn(0, 255)
        }

        val dstRect = RectF(
            -drawWidth / 2f,
            -drawHeight / 2f,
            drawWidth / 2f,
            drawHeight / 2f
        )

        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(transform.rotationDegrees)
        canvas.drawBitmap(stickerBitmap, null, dstRect, paint)
        canvas.restore()
    }
}
