package com.djgyansingh.videomasterai.ai

import android.graphics.Bitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Sequential, memory-conscious AI processing for decoded video frames.
 *
 * The caller supplies frames in presentation order and consumes each transparent
 * result before the next frame is processed. This avoids retaining an entire video
 * in memory. This class does NOT decode or encode MP4 and does NOT handle audio;
 * a MediaCodec/MediaMuxer adapter must provide those responsibilities.
 */
class VideoBackgroundRemovalFramePipeline(
    confidenceThreshold: Float = 0.55f
) {
    private val processor = VideoFrameSegmentationProcessor(confidenceThreshold)

    @Volatile
    private var cancelled = false

    /** Request cancellation. The active ML Kit inference may finish before stopping. */
    fun cancel() {
        cancelled = true
    }

    /**
     * Process decoded frames sequentially.
     *
     * [onFrameReady] must consume/copy the result synchronously and should not retain
     * many bitmaps. The pipeline recycles each generated output after the callback.
     * Input frames remain owned by the caller and are never recycled here.
     *
     * Returns the number of successfully processed frames.
     */
    suspend fun processFrames(
        frames: Sequence<Bitmap>,
        onProgress: (processedFrames: Int) -> Unit = {},
        onFrameReady: (frameIndex: Int, transparentFrame: Bitmap) -> Unit
    ): Int = withContext(Dispatchers.Default) {
        cancelled = false
        var processed = 0

        try {
            for (frame in frames) {
                coroutineContext.ensureActive()
                if (cancelled) throw CancellationException("Background removal cancelled")

                val transparent = processor.processFrame(frame)
                try {
                    if (cancelled) throw CancellationException("Background removal cancelled")
                    onFrameReady(processed, transparent)
                    processed += 1
                    onProgress(processed)
                } finally {
                    if (!transparent.isRecycled) transparent.recycle()
                }
            }
            processed
        } catch (error: Throwable) {
            if (error is CancellationException) throw error
            throw error
        }
    }

    fun close() {
        processor.close()
    }
}
