package com.djgyansingh.videomasterai.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import java.io.File

/**
 * Composites a transparent background-removal PNG frame over either a solid
 * color or a supplied background image. The returned bitmap is fully opaque
 * when the supplied background is opaque.
 *
 * This class prepares frames for a later video encoder; it does not create MP4.
 */
class VideoBackgroundRemovalFrameCompositor {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    /** Draws [foreground] over [backgroundColor] and returns a new bitmap. */
    fun compositeOnColor(
        foreground: Bitmap,
        backgroundColor: Int = Color.BLACK
    ): Bitmap {
        require(!foreground.isRecycled) { "Foreground bitmap has been recycled." }
        val output = Bitmap.createBitmap(
            foreground.width,
            foreground.height,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        canvas.drawColor(backgroundColor)
        canvas.drawBitmap(foreground, 0f, 0f, paint)
        return output
    }

    /**
     * Draws [foreground] over [backgroundImage]. The background is center-cropped
     * to fill the foreground dimensions; the foreground keeps its original size.
     */
    fun compositeOnImage(
        foreground: Bitmap,
        backgroundImage: Bitmap
    ): Bitmap {
        require(!foreground.isRecycled) { "Foreground bitmap has been recycled." }
        require(!backgroundImage.isRecycled) { "Background bitmap has been recycled." }

        val output = Bitmap.createBitmap(
            foreground.width,
            foreground.height,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(output)
        val source = centerCropSourceRect(
            backgroundImage.width,
            backgroundImage.height,
            foreground.width,
            foreground.height
        )
        canvas.drawBitmap(
            backgroundImage,
            source,
            Rect(0, 0, foreground.width, foreground.height),
            paint
        )
        canvas.drawBitmap(foreground, 0f, 0f, paint)
        return output
    }

    /**
     * Reads a transparent PNG frame and composites it over a solid color.
     * Caller owns and must recycle the returned bitmap.
     */
    fun compositePngFileOnColor(
        pngFile: File,
        backgroundColor: Int = Color.BLACK
    ): Bitmap {
        require(pngFile.isFile && pngFile.canRead()) {
            "PNG frame is missing or unreadable: ${pngFile.absolutePath}"
        }
        val foreground = BitmapFactoryCompat.decode(pngFile)
            ?: error("Could not decode PNG frame: ${pngFile.name}")
        return try {
            compositeOnColor(foreground, backgroundColor)
        } finally {
            foreground.recycle()
        }
    }

    private fun centerCropSourceRect(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int,
        targetHeight: Int
    ): Rect {
        require(sourceWidth > 0 && sourceHeight > 0)
        val sourceRatio = sourceWidth.toFloat() / sourceHeight
        val targetRatio = targetWidth.toFloat() / targetHeight
        return if (sourceRatio > targetRatio) {
            val cropWidth = (sourceHeight * targetRatio).toInt().coerceAtLeast(1)
            val left = (sourceWidth - cropWidth) / 2
            Rect(left, 0, left + cropWidth, sourceHeight)
        } else {
            val cropHeight = (sourceWidth / targetRatio).toInt().coerceAtLeast(1)
            val top = (sourceHeight - cropHeight) / 2
            Rect(0, top, sourceWidth, top + cropHeight)
        }
    }
}

/** Small wrapper keeps bitmap decoding in one place. */
private object BitmapFactoryCompat {
    fun decode(file: File): Bitmap? = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
}
