
package com.djgyansingh.videomasterai.effects

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.LayerType

class OverlayCompositor(
    private val pipTransformEngine: PipTransformEngine =
        PipTransformEngine(),

    private val textOverlayRenderer: TextOverlayRenderer =
        TextOverlayRenderer(),

    private val stickerOverlayRenderer: StickerOverlayRenderer =
        StickerOverlayRenderer()
) {

    fun compositeOverlays(
        baseFrame: Bitmap,
        overlayClips: List<Clip>,
        timelinePositionMs: Long,
        stickerBitmaps: Map<String, Bitmap> = emptyMap(),
        pipBitmaps: Map<String, Bitmap> = emptyMap()
    ): Bitmap {

        if (baseFrame.isRecycled) return baseFrame

        val output = baseFrame.copy(
            Bitmap.Config.ARGB_8888,
            true
        ) ?: return baseFrame

        val canvas = Canvas(output)

        val frameWidth = output.width
        val frameHeight = output.height

        overlayClips.forEach { clip ->

            if (clip.isMuted) return@forEach

            val duration = clip.durationMs.coerceAtLeast(0L)

            val clipEndMs = clip.startTimeMs + duration

            if (
                timelinePositionMs < clip.startTimeMs ||
                timelinePositionMs >= clipEndMs
            ) {
                return@forEach
            }

            val clipLocalTimeMs = (
                timelinePositionMs - clip.startTimeMs
            ).coerceAtLeast(0L)

            when (clip.layerType) {

                LayerType.PIP -> {

                    val pipBitmap =
                        pipBitmaps[clip.id]
                            ?: pipBitmaps[clip.uri.toString()]

                    if (
                        pipBitmap != null &&
                        !pipBitmap.isRecycled
                    ) {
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

                LayerType.TEXT -> {

                    val style =
                        textOverlayRenderer.resolveStyleForClip(clip)

                    textOverlayRenderer.drawTextOverlay(
                        canvas = canvas,
                        frameWidth = frameWidth,
                        frameHeight = frameHeight,
                        style = style
                    )
                }

                LayerType.STICKER -> {

                    val stickerBitmap =
                        stickerBitmaps[clip.id]
                            ?: stickerBitmaps[clip.uri.toString()]

                    val transform =
                        stickerOverlayRenderer.evaluateTransform(
                            clip,
                            clipLocalTimeMs
                        )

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

        if (pipBitmap.isRecycled) return

        val transform =
            pipTransformEngine.evaluateAt(
                clip,
                clipLocalTimeMs
            )

        if (
            !transform.alpha.isFinite() ||
            transform.alpha <= 0f
        ) {
            return
        }

        val safeScale = transform.scale
            .takeIf { it.isFinite() }
            ?.coerceIn(0.05f, 8f)
            ?: 1f

        val baseWidth =
            frameWidth * 0.45f * safeScale

        val aspect = if (pipBitmap.height > 0) {
            pipBitmap.width.toFloat() /
                pipBitmap.height.toFloat()
        } else {
            16f / 9f
        }

        val baseHeight = baseWidth / aspect

        val offsetX = transform.offsetX
            .takeIf { it.isFinite() } ?: 0f

        val offsetY = transform.offsetY
            .takeIf { it.isFinite() } ?: 0f

        val centerX =
            frameWidth * (0.5f + offsetX * 0.45f)

        val centerY =
            frameHeight * (0.5f + offsetY * 0.45f)

        val rotation = transform.rotationDegrees
            .takeIf { it.isFinite() } ?: 0f

        val paint = Paint(
            Paint.ANTI_ALIAS_FLAG or
                Paint.FILTER_BITMAP_FLAG
        ).apply {
            alpha = (
                transform.alpha.coerceIn(0f, 1f) * 255f
            ).toInt().coerceIn(0, 255)
        }

        val rect = RectF(
            -baseWidth / 2f,
            -baseHeight / 2f,
            baseWidth / 2f,
            baseHeight / 2f
        )

        canvas.save()

        try {
            canvas.translate(centerX, centerY)
            canvas.rotate(rotation)

            canvas.drawBitmap(
                pipBitmap,
                null,
                rect,
                paint
            )
        } finally {
            canvas.restore()
        }
    }
}
