package com.djgyansingh.videomasterai.ai

import android.content.Context
import android.graphics.Color
import android.net.Uri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

/**
 * Coordinates transparent-frame extraction, MP4 encoding and optional original-audio muxing.
 *
 * Run export() from a coroutine. The expensive work is dispatched to Dispatchers.IO.
 * Call cancel() from a UI cancellation action.
 */
class VideoBackgroundRemovalExportPipeline(
    context: Context,
    private val frameController: VideoBackgroundRemovalExportController =
        VideoBackgroundRemovalExportController(context.applicationContext)
) {
    private val appContext = context.applicationContext
    private val cancelled = AtomicBoolean(false)

    @Volatile
    private var activeEncoder: VideoBackgroundRemovalMp4Encoder? = null

    @Volatile
    private var activeAudioMuxer: VideoBackgroundRemovalAudioMuxer? = null

    fun cancel() {
        cancelled.set(true)
        activeEncoder?.cancel()
        activeAudioMuxer?.cancel()
    }

    suspend fun export(
        videoUri: Uri,
        outputFile: File,
        width: Int,
        height: Int,
        frameIntervalMs: Long = 100L,
        bitRate: Int = 8_000_000,
        backgroundColor: Int = Color.BLACK,
        includeOriginalAudio: Boolean = true,
        onProgress: (VideoBackgroundRemovalExportProgress) -> Unit = {}
    ): File = withContext(Dispatchers.IO) {
        require(width > 0 && height > 0) { "Output width और height सही होनी चाहिए।" }
        require(frameIntervalMs > 0L) { "Frame interval शून्य से बड़ा होना चाहिए।" }
        require(bitRate > 0) { "Video bitrate सही होना चाहिए।" }

        cancelled.set(false)

        val parent = outputFile.absoluteFile.parentFile
            ?: throw IllegalArgumentException("Output file का parent folder उपलब्ध नहीं है।")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IllegalStateException("Output folder बनाया नहीं जा सका: ${parent.absolutePath}")
        }

        val frameDirectory = File(
            appContext.cacheDir,
            "background_removal_frames_${System.currentTimeMillis()}"
        )
        val silentVideo = if (includeOriginalAudio) {
            File(parent, "${outputFile.nameWithoutExtension}_silent_${System.currentTimeMillis()}.mp4")
        } else {
            outputFile
        }

        var frameFiles: List<File> = emptyList()
        var totalFrames = 0

        try {
            checkNotCancelled(onProgress)

            onProgress(
                VideoBackgroundRemovalExportProgress(
                    processedFrames = 0,
                    totalFrames = 0,
                    status = VideoBackgroundRemovalExportProgress.Status.PREPARING,
                    message = "वीडियो के frames तैयार किए जा रहे हैं…"
                )
            )

            val frameResult = frameController.exportTransparentFrames(
                videoUri = videoUri,
                outputDirectory = frameDirectory,
                frameIntervalMs = frameIntervalMs,
                onProgress = { progress ->
                    checkNotCancelled(onProgress)
                    // Controller completion means frame extraction is complete, not MP4 export.
                    if (progress.status != VideoBackgroundRemovalExportProgress.Status.COMPLETED) {
                        onProgress(progress)
                    }
                }
            )

            frameFiles = frameResult.frameFiles
            totalFrames = frameFiles.size
            if (frameFiles.isEmpty()) {
                throw IllegalStateException("Background removal से कोई frame नहीं बना।")
            }
            checkNotCancelled(onProgress)

            // Match the encoded frame rate to the frame sampling interval.
            val frameRate = (1000.0 / frameIntervalMs.toDouble())
                .roundToInt()
                .coerceIn(1, 60)

            val encoder = VideoBackgroundRemovalMp4Encoder(
                width = width,
                height = height,
                frameRate = frameRate,
                bitRate = bitRate,
                backgroundColor = backgroundColor
            )
            activeEncoder = encoder

            try {
                encoder.encodePngFrames(
                    pngFrames = frameFiles,
                    outputFile = silentVideo,
                    onProgress = { processed, total ->
                        checkNotCancelled(onProgress)
                        onProgress(
                            VideoBackgroundRemovalExportProgress(
                                processedFrames = processed.coerceAtLeast(0),
                                totalFrames = total.coerceAtLeast(0),
                                status = VideoBackgroundRemovalExportProgress.Status.ENCODING,
                                message = "MP4 वीडियो encode हो रहा है…"
                            )
                        )
                    }
                )
            } finally {
                activeEncoder = null
                encoder.close()
            }

            checkNotCancelled(onProgress)

            val finalFile = if (includeOriginalAudio) {
                val muxer = VideoBackgroundRemovalAudioMuxer(appContext)
                activeAudioMuxer = muxer
                try {
                    muxer.muxOriginalAudio(
                        silentVideoMp4 = silentVideo,
                        originalVideoUri = videoUri,
                        outputMp4 = outputFile,
                        onProgress = { fraction ->
                            checkNotCancelled(onProgress)
                            val percent = (fraction.coerceIn(0f, 1f) * 100f).roundToInt()
                            onProgress(
                                VideoBackgroundRemovalExportProgress(
                                    processedFrames = percent,
                                    totalFrames = 100,
                                    status = VideoBackgroundRemovalExportProgress.Status.ENCODING,
                                    message = "Original audio जोड़ा जा रहा है…"
                                )
                            )
                        }
                    )
                } finally {
                    activeAudioMuxer = null
                }
            } else {
                outputFile
            }

            checkNotCancelled(onProgress)
            if (!finalFile.exists() || finalFile.length() <= 0L) {
                throw IllegalStateException("Final MP4 file सही तरह से तैयार नहीं हुई।")
            }

            onProgress(
                VideoBackgroundRemovalExportProgress(
                    processedFrames = totalFrames,
                    totalFrames = totalFrames,
                    status = VideoBackgroundRemovalExportProgress.Status.COMPLETED,
                    message = "Background removal video export पूरा हुआ।"
                )
            )
            finalFile
        } catch (cancel: CancellationException) {
            outputFile.delete()
            silentVideo.takeIf { it != outputFile }?.delete()
            onProgress(
                VideoBackgroundRemovalExportProgress(
                    processedFrames = 0,
                    totalFrames = totalFrames,
                    status = VideoBackgroundRemovalExportProgress.Status.CANCELLED,
                    message = "Export रद्द कर दिया गया।"
                )
            )
            throw cancel
        } catch (error: Throwable) {
            outputFile.delete()
            silentVideo.takeIf { it != outputFile }?.delete()
            onProgress(
                VideoBackgroundRemovalExportProgress(
                    processedFrames = 0,
                    totalFrames = totalFrames,
                    status = VideoBackgroundRemovalExportProgress.Status.FAILED,
                    message = error.message ?: "Video export असफल हुआ।"
                )
            )
            throw error
        } finally {
            activeEncoder = null
            activeAudioMuxer = null
            frameFiles.forEach { it.delete() }
            frameDirectory.deleteRecursively()
        }
    }

    private fun checkNotCancelled(
        onProgress: (VideoBackgroundRemovalExportProgress) -> Unit
    ) {
        if (cancelled.get()) {
            throw CancellationException("Background removal export cancelled")
        }
    }
}
