package com.djgyansingh.videomasterai.ai

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * End-to-end frame processor: decodes a source video, runs ML Kit selfie
 * segmentation on each sampled frame, and writes transparent PNG frames.
 *
 * This class intentionally does not claim to create MP4. Standard MP4/H.264
 * does not preserve alpha. A separate encoder/muxer is required for a chosen
 * opaque background, or an alpha-capable output format for transparency.
 */
class VideoBackgroundRemovalProcessor(
    context: Context,
    private val confidenceThreshold: Float = 0.55f
) {
    private val appContext = context.applicationContext
    @Volatile private var cancelRequested = false

    fun cancel() {
        cancelRequested = true
    }

    suspend fun processToPngFrames(
        sourceUri: Uri,
        outputDirectory: File,
        frameIntervalMs: Long = 100L,
        onProgress: (processedFrames: Int, estimatedTotalFrames: Int) -> Unit = { _, _ -> }
    ): List<File> = withContext(Dispatchers.IO) {
        require(frameIntervalMs >= 33L) { "Frame interval must be at least 33 ms." }
        cancelRequested = false
        if (!outputDirectory.exists() && !outputDirectory.mkdirs()) {
            error("Output directory could not be created: ${outputDirectory.absolutePath}")
        }
        require(outputDirectory.isDirectory) { "Output path is not a directory." }

        val decoder = VideoBackgroundRemovalFrameDecoder(appContext)
        val segmenter = VideoFrameSegmentationProcessor(confidenceThreshold)
        val outputFiles = mutableListOf<File>()
        try {
            decoder.decodeFrames(
                videoUri = sourceUri,
                frameIntervalMs = frameIntervalMs,
                onProgress = onProgress
            ) { index, _, sourceFrame ->
                coroutineContext.ensureActive()
                if (cancelRequested) throw CancellationException("Background removal cancelled")

                val transparentFrame = segmenter.processFrame(sourceFrame)
                try {
                    if (cancelRequested) throw CancellationException("Background removal cancelled")
                    val target = File(outputDirectory, "frame_${index.toString().padStart(6, '0')}.png")
                    FileOutputStream(target).use { stream ->
                        check(transparentFrame.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                            "PNG encoding failed for frame $index"
                        }
                        stream.flush()
                    }
                    outputFiles += target
                } finally {
                    if (!transparentFrame.isRecycled) transparentFrame.recycle()
                }
            }
            outputFiles.toList()
        } catch (error: Throwable) {
            // Avoid leaving a misleading partial result after cancellation/failure.
            outputFiles.forEach { file -> runCatching { file.delete() } }
            throw error
        } finally {
            decoder.cancel()
            segmenter.close()
        }
    }
}
