package com.djgyansingh.videomasterai.effects

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.TrackType

class OverlayCompositor(
    private val pipTransformEngine: PipTransformEngine = PipTransformEngine(),
    private val textOverlayRenderer: TextOverlayRenderer = TextOverlayRenderer(),
    private val stickerOverlayRenderer: StickerOverlayRenderer = StickerOverlayRenderer()
) {

    fun compositeOverlays(
        baseFrame: Bitmap,
        overlayClips: List<Clip>,
        timelinePositionMs: Long,
        stickerBitmaps: Map<String, Bitmap> = emptyMap(),
        pipBitmaps: Map<String, Bitmap> = emptyMap()
    ): Bitmap {
        if (baseFrame.isRecycled) return baseFrame

        val output = baseFrame.copy(baseFrame.config ?: Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(output)
        val frameWidth = output.width
        val frameHeight = output.height

        for (clip in overlayClips) {
            val endMs = clip.startTimeMs + clip.durationMs
            if (timelinePositionMs < clip.startTimeMs || timelinePositionMs > endMs) {
                continue
            }
            val clipLocalTimeMs = (timelinePositionMs - clip.startTimeMs).coerceAtLeast(0L)

            when (clip.trackType) {
                TrackType.PIP -> {
                    val pipBitmap = pipBitmaps[clip.id] ?: pipBitmaps[clip.mediaUri]
                    if (pipBitmap != null && !pipBitmap.isRecycled) {
                        drawPipLayer(
                            canvas = canvas,
                            pipBitmap = pipBitmap,
                            frameWidth = frameWidth,
                            frameHeight = frameHeight,
                            clip = clip,
                            clipLocalTimeMs = clipLocalTimeMs
                        )
                    }
                }

                TrackType.TEXT -> {
                    val style = textOverlayRenderer.resolveStyleForClip(clip)
                    textOverlayRenderer.drawTextOverlay(
                        canvas = canvas,
                        frameWidth = frameWidth,
                        frameHeight = frameHeight,
                        style = style
                    )
                }

                TrackType.STICKER -> {
                    val stickerBitmap = stickerBitmaps[clip.id] ?: stickerBitmaps[clip.mediaUri]
                    val transform = stickerOverlayRenderer.evaluateTransform(clip, clipLocalTimeMs)
                    stickerOverlayRenderer.drawSticker(
                        canvas = canvas,
                        stickerBitmap = stickerBitmap,
                        frameWidth = frameWidth,
                        frameHeight = frameHeight,
                        transform = transform
                    )
                }

                else -> Unit
            }
        }

        return output
    }

    private fun drawPipLayer(
        canvas: Canvas,
        pipBitmap: Bitmap,
        frameWidth: Int,
        frameHeight: Int,
        clip: Clip,
        clipLocalTimeMs: Long
    ) {
        val transform = pipTransformEngine.evaluateAt(clip, clipLocalTimeMs)
        if (transform.alpha <= 0f) return

        val baseWidth = frameWidth * 0.45f * transform.scale
        val aspect = if (pipBitmap.height > 0) {
            pipBitmap.width.toFloat() / pipBitmap.height.toFloat()
        } else {
            16f / 9f
        }
        val baseHeight = baseWidth / aspect

        val centerX = frameWidth * (0.5f + transform.offsetX * 0.45f)
        val centerY = frameHeight * (0.5f + transform.offsetY * 0.45f)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (transform.alpha * 255f).toInt().coerceIn(0, 255)
        }

        val rect = RectF(
            -baseWidth / 2f,
            -baseHeight / 2f,
            baseWidth / 2f,
            baseHeight / 2f
        )

        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.rotate(transform.rotationDegrees)
        canvas.drawBitmap(pipBitmap, null, rect, paint)
        canvas.restore()
    }
}
