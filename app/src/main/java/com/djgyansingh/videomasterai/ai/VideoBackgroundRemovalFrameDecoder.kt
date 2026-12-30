package com.djgyansingh.videomasterai.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Reads video frames at a configurable interval without loading the whole video
 * into memory. Each bitmap is valid only during [onFrame]. The receiver must
 * finish consuming or copying it before returning; this class recycles it.
 *
 * This is a frame-decoding helper, not an MP4 encoder/muxer.
 */
class VideoBackgroundRemovalFrameDecoder(context: Context) {
    private val appContext = context.applicationContext

    @Volatile
    private var cancelRequested = false

    fun cancel() {
        cancelRequested = true
    }

    suspend fun decodeFrames(
        videoUri: Uri,
        frameIntervalMs: Long = 100L,
        onProgress: (processedFrames: Int, estimatedTotalFrames: Int) -> Unit = { _, _ -> },
        onFrame: suspend (frameIndex: Int, presentationTimeUs: Long, bitmap: Bitmap) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        require(frameIntervalMs >= 33L) {
            "Frame interval must be at least 33 ms to avoid excessive memory and CPU use."
        }
        cancelRequested = false

        val retriever = MediaMetadataRetriever()
        var processed = 0
        try {
            retriever.setDataSource(appContext, videoUri)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: 0L

            require(durationMs > 0L) { "वीडियो की अवधि पढ़ी नहीं जा सकी।" }
            val estimatedTotal = ((durationMs + frameIntervalMs - 1L) / frameIntervalMs)
                .coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

            var timeMs = 0L
            while (timeMs < durationMs) {
                coroutineContext.ensureActive()
                if (cancelRequested) throw CancellationException("Video frame decoding cancelled")

                val bitmap = retriever.getFrameAtTime(
                    timeMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST
                )
                if (bitmap != null) {
                    try {
                        if (cancelRequested) {
                            throw CancellationException("Video frame decoding cancelled")
                        }
                        onFrame(processed, timeMs * 1_000L, bitmap)
                        processed += 1
                        onProgress(processed, estimatedTotal)
                    } finally {
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }
                timeMs += frameIntervalMs
            }
            processed
        } finally {
            retriever.release()
        }
    }
}
