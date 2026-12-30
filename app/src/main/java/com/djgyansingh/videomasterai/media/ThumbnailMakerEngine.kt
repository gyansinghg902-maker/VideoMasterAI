package com.djgyansingh.videomasterai.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Environment
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max

/** Extracts a real video frame and saves a composed PNG thumbnail locally. */
object ThumbnailMakerEngine {

    enum class Preset(val width: Int, val height: Int) {
        YOUTUBE_16_9(1280, 720),
        SHORTS_9_16(720, 1280),
        SQUARE_1_1(1080, 1080)
    }

    interface Callback {
        fun onStarted()
        fun onCompleted(file: File)
        fun onError(message: String)
    }

    private val executor = Executors.newSingleThreadExecutor()
    private val cancelled = AtomicBoolean(false)

    /**
     * @param positionMs frame position in the source video; negative values use the first frame.
     * @param headline optional title drawn over a dark translucent bottom band.
     */
    fun create(
        context: Context,
        source: Uri,
        preset: Preset = Preset.YOUTUBE_16_9,
        positionMs: Long = 0L,
        headline: String = "",
        callback: Callback
    ) {
        cancelled.set(false)
        callback.onStarted()
        val app = context.applicationContext
        executor.execute {
            var retriever: MediaMetadataRetriever? = null
            var frame: Bitmap? = null
            var outputBitmap: Bitmap? = null
            try {
                retriever = MediaMetadataRetriever()
                retriever.setDataSource(app, source)
                val durationMs = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_DURATION
                )?.toLongOrNull() ?: 0L
                val safePosition = positionMs.coerceIn(0L, max(0L, durationMs - 1L))
                frame = retriever.getFrameAtTime(
                    safePosition * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST_SYNC
                ) ?: error("वीडियो से frame नहीं मिल पाया।")
                if (cancelled.get()) return@execute

                val width = preset.width
                val height = preset.height
                outputBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(outputBitmap)
                canvas.drawColor(Color.BLACK)

                // Center-crop source frame to fill the selected thumbnail ratio.
                val scale = max(width.toFloat() / frame.width, height.toFloat() / frame.height)
                val scaledWidth = (frame.width * scale).toInt()
                val scaledHeight = (frame.height * scale).toInt()
                val left = (width - scaledWidth) / 2
                val top = (height - scaledHeight) / 2
                val destination = Rect(left, top, left + scaledWidth, top + scaledHeight)
                val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                canvas.drawBitmap(frame, null, destination, bitmapPaint)

                if (headline.isNotBlank()) {
                    val bandHeight = (height * 0.24f).toInt()
                    val bandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.argb(190, 16, 11, 29)
                    }
                    canvas.drawRect(0f, (height - bandHeight).toFloat(), width.toFloat(), height.toFloat(), bandPaint)
                    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = Color.WHITE
                        textSize = height * 0.075f
                        typeface = android.graphics.Typeface.create(
                            android.graphics.Typeface.DEFAULT,
                            android.graphics.Typeface.BOLD
                        )
                        setShadowLayer(4f, 2f, 2f, Color.BLACK)
                    }
                    val maxTextWidth = width * 0.88f
                    var text = headline.trim()
                    while (textPaint.measureText(text) > maxTextWidth && text.length > 4) {
                        text = text.dropLast(2).trimEnd() + "…"
                    }
                    val x = (width - textPaint.measureText(text)) / 2f
                    val y = height - bandHeight / 2f + textPaint.textSize / 3f
                    canvas.drawText(text, x, y, textPaint)
                }

                if (cancelled.get()) return@execute
                val directory = File(
                    app.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: app.filesDir,
                    "VideoMasterAI/Thumbnails"
                )
                if (!directory.exists() && !directory.mkdirs()) {
                    error("Thumbnail folder नहीं बन पाया।")
                }
                val output = File(directory, "VMAI_Thumbnail_${System.currentTimeMillis()}.png")
                FileOutputStream(output).use { stream ->
                    if (!outputBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        error("PNG thumbnail save नहीं हो पाया।")
                    }
                    stream.flush()
                }
                callback.onCompleted(output)
            } catch (error: Exception) {
                if (!cancelled.get()) {
                    callback.onError(error.localizedMessage ?: "Thumbnail बनाना विफल हुआ।")
                }
            } finally {
                runCatching { retriever?.release() }
                if (frame !== outputBitmap) runCatching { frame?.recycle() }
                runCatching { outputBitmap?.recycle() }
            }
        }
    }

    fun cancel() {
        cancelled.set(true)
    }
}
