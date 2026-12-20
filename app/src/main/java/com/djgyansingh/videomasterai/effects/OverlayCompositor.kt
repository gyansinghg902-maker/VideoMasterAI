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

        if (output.width <= 0 || output.height <= 0) {
            return output
        }

        val canvas = Canvas(output)
        val frameWidth = output.width
        val frameHeight = output.height

        overlayClips.forEach { clip ->

            if (clip.isMuted) return@forEach

            val startMs = clip.startTimeMs.coerceAtLeast(0L)

            val durationMs = (
                clip.timelineDurationMs.takeIf { it > 0L }
                    ?: clip.durationMs
                ).coerceAtLeast(0L)

            if (durationMs <= 0L) return@forEach

            val endMs = if (Long.MAX_VALUE - startMs < durationMs) {
                Long.MAX_VALUE
            } else {
                startMs + durationMs
            }

            if (
                timelinePositionMs < startMs ||
                timelinePositionMs >= endMs
            ) {
                return@forEach
            }

            val localTimeMs = (
                timelinePositionMs - startMs
            ).coerceAtLeast(0L)

            when (clip.layerType) {

                LayerType.PIP -> {
                    val bitmap = pipBitmaps[clip.id]
                        ?: pipBitmaps[clip.uri.toString()]

                    if (bitmap != null && !bitmap.isRecycled) {
                        drawPipLayer(
                            canvas = canvas,
                            pipBitmap = bitmap,
                            frameWidth = frameWidth,
                            frameHeight = frameHeight,
                            clip = clip,
                            clipLocalTimeMs = localTimeMs
                        )
                    }
                }

                LayerType.TEXT -> {
                    val style =
                        textOverlayRenderer.resolveStyleForClip(
                            clip = clip,
                            clipLocalTimeMs = localTimeMs
                        )

                    textOverlayRenderer.drawTextOverlay(
                        canvas = canvas,
                        frameWidth = frameWidth,
                        frameHeight = frameHeight,
                        style = style
                    )
                }

                LayerType.STICKER -> {
                    val bitmap = stickerBitmaps[clip.id]
                        ?: stickerBitmaps[clip.uri.toString()]

                    val transform =
                        stickerOverlayRenderer.evaluateTransform(
                            clip = clip,
                            clipLocalTimeMs = localTimeMs
                        )

                    stickerOverlayRenderer.drawSticker(
                        canvas = canvas,
                        stickerBitmap = bitmap,
                        frameWidth = frameWidth,
                        frameHeight = frameHeight,
                        transform = transform.copy(
                            alpha = (
                                transform.alpha *
                                    clip.opacity.coerceIn(0f, 1f)
                                ).coerceIn(0f, 1f)
                        )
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
        if (pipBitmap.width <= 0 || pipBitmap.height <= 0) return

        val transform = pipTransformEngine.evaluateAt(
            clip,
            clipLocalTimeMs
        )

        val combinedAlpha = (
            transform.alpha *
                clip.opacity.coerceIn(0f, 1f)
            ).coerceIn(0f, 1f)

        if (!combinedAlpha.isFinite() || combinedAlpha <= 0f) {
            return
        }

        val safeScale = transform.scale
            .takeIf { it.isFinite() }
            ?.coerceIn(0.05f, 8f)
            ?: 1f

        val baseWidth = frameWidth * 0.45f * safeScale

        val aspect = pipBitmap.width.toFloat() /
            pipBitmap.height.toFloat()

        if (!aspect.isFinite() || aspect <= 0f) return

        val baseHeight = baseWidth / aspect

        val offsetX = transform.offsetX
            .takeIf { it.isFinite() } ?: 0f

        val offsetY = transform.offsetY
            .takeIf { it.isFinite() } ?: 0f

        val centerX = frameWidth * (0.5f + offsetX * 0.45f)
        val centerY = frameHeight * (0.5f + offsetY * 0.45f)

        val rotation = transform.rotationDegrees
            .takeIf { it.isFinite() } ?: 0f

        val paint = Paint(
            Paint.ANTI_ALIAS_FLAG or
                Paint.FILTER_BITMAP_FLAG
        ).apply {
            alpha = (combinedAlpha * 255f)
                .toInt()
                .coerceIn(0, 255)
        }

        val rect = RectF(
            -baseWidth / 2f,
            -baseHeight / 2f,
            baseWidth / 2f,
            baseHeight / 2f
        )

        val saveCount = canvas.save()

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
            canvas.restoreToCount(saveCount)
        }
    }
}
