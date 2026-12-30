package com.djgyansingh.videomasterai.ai

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import com.djgyansingh.videomasterai.engine.CutBackgroundConfig
import com.djgyansingh.videomasterai.engine.CutBackgroundMode
import com.djgyansingh.videomasterai.engine.CutBackgroundRemovalEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

/**
 * Extracts video frames, applies the project's CutBackgroundRemovalEngine,
 * and writes the processed frames as PNG files.
 *
 * Important: this controller does NOT create an MP4 and does NOT copy audio.
 * A separate MediaCodec/MediaMuxer export stage is required for that.
 */
class VideoBackgroundRemovalExportController(
    context: Context,
    private val engine: CutBackgroundRemovalEngine = CutBackgroundRemovalEngine()
) {
    private val appContext = context.applicationContext

    data class Result(
        val outputDirectory: File,
        val frameFiles: List<File>,
        val durationMs: Long,
        val frameIntervalMs: Long
    )

    /**
     * Processes a video URI into transparent PNG frames.
     * [onProgress] receives immutable progress snapshots.
     * The returned directory belongs to the caller and can be deleted when no longer needed.
     */
    suspend fun exportTransparentFrames(
        videoUri: Uri,
        outputDirectory: File,
        frameIntervalMs: Long = 100L,
        config: CutBackgroundConfig = CutBackgroundConfig(
            mode = CutBackgroundMode.TRANSPARENT
        ),
        onProgress: (VideoBackgroundRemovalExportProgress) -> Unit = {}
    ): Result = withContext(Dispatchers.IO) {
        require(frameIntervalMs >= 33L) { "Frame interval must be at least 33 ms." }
        require(config.mode == CutBackgroundMode.TRANSPARENT) {
            "Transparent PNG export requires TRANSPARENT mode."
        }

        if (!outputDirectory.exists() && !outputDirectory.mkdirs()) {
            throw IllegalStateException("Could not create output directory: $outputDirectory")
        }
        if (!outputDirectory.isDirectory) {
            throw IllegalArgumentException("Output path is not a directory.")
        }

        val retriever = MediaMetadataRetriever()
        val frameFiles = mutableListOf<File>()
        var processed = 0
        var totalFrames = 0
        var durationMs = 0L

        try {
            retriever.setDataSource(appContext, videoUri)
            durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull()?.coerceAtLeast(0L)
                ?: throw IllegalArgumentException("Could not read video duration.")

            require(durationMs > 0L) { "The selected video is empty or invalid." }
            totalFrames = ((durationMs + frameIntervalMs - 1L) / frameIntervalMs)
                .coerceAtLeast(1L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()

            onProgress(VideoBackgroundRemovalExportProgress.preparing(totalFrames))

            var frameIndex = 0
            var timestampMs = 0L
            while (timestampMs < durationMs) {
                coroutineContext.ensureActive()
                val bitmap = retriever.getFrameAtTime(
                    timestampMs * 1_000L,
                    MediaMetadataRetriever.OPTION_CLOSEST
                )

                if (bitmap != null) {
                    var processedBitmap: Bitmap? = null
                    try {
                        processedBitmap = engine.removeBackgroundFromFrame(bitmap, config)
                            ?: throw IllegalStateException("Background removal failed at frame $frameIndex.")

                        val outputFile = File(
                            outputDirectory,
                            "background_removed_${frameIndex.toString().padStart(6, '0')}.png"
                        )
                        FileOutputStream(outputFile).use { stream ->
                            if (!processedBitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                                throw IllegalStateException("Could not write frame $frameIndex.")
                            }
                            stream.flush()
                        }
                        frameFiles += outputFile
                        processed++
                    } finally {
                        if (processedBitmap != null && processedBitmap !== bitmap && !processedBitmap.isRecycled) {
                            processedBitmap.recycle()
                        }
                        if (!bitmap.isRecycled) bitmap.recycle()
                    }
                }

                onProgress(VideoBackgroundRemovalExportProgress.processing(processed, totalFrames))
                frameIndex++
                timestampMs += frameIntervalMs
            }

            if (frameFiles.isEmpty()) {
                throw IllegalStateException("No video frames could be decoded.")
            }

            onProgress(VideoBackgroundRemovalExportProgress.completed(totalFrames))
            Result(
                outputDirectory = outputDirectory,
                frameFiles = frameFiles.toList(),
                durationMs = durationMs,
                frameIntervalMs = frameIntervalMs
            )
        } catch (cancelled: CancellationException) {
            frameFiles.forEach { it.delete() }
            onProgress(VideoBackgroundRemovalExportProgress.cancelled(processed, totalFrames))
            throw cancelled
        } catch (error: Exception) {
            frameFiles.forEach { it.delete() }
            onProgress(
                VideoBackgroundRemovalExportProgress.failed(
                    processed,
                    totalFrames,
                    error.message ?: "Background removal export failed."
                )
            )
            throw error
        } finally {
            retriever.release()
        }
    }
}
