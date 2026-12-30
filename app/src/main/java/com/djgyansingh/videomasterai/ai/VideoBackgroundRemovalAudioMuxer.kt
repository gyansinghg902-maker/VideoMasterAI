package com.djgyansingh.videomasterai.ai

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Combines a rendered MP4 video track with the original video's audio track.
 * Both tracks are copied without re-encoding.
 */
class VideoBackgroundRemovalAudioMuxer(
    private val context: Context
) {
    private val cancelled = AtomicBoolean(false)

    fun cancel() {
        cancelled.set(true)
    }

    /**
     * [silentVideoMp4] must contain the processed video track.
     * [originalVideoUri] supplies the original audio track.
     * Existing [outputMp4] is replaced.
     */
    @Throws(Exception::class)
    fun muxOriginalAudio(
        silentVideoMp4: File,
        originalVideoUri: Uri,
        outputMp4: File,
        onProgress: (Float) -> Unit = {}
    ): File {
        require(silentVideoMp4.isFile && silentVideoMp4.length() > 0L) {
            "Rendered MP4 does not exist or is empty."
        }
        require(outputMp4.extension.equals("mp4", ignoreCase = true)) {
            "Output file must have an .mp4 extension."
        }

        cancelled.set(false)
        outputMp4.parentFile?.let {
            require(it.exists() || it.mkdirs()) { "Cannot create output directory." }
        }
        if (outputMp4.exists() && !outputMp4.delete()) {
            throw IllegalStateException("Cannot replace output MP4.")
        }

        val videoExtractor = MediaExtractor()
        val audioExtractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var completed = false

        try {
            videoExtractor.setDataSource(silentVideoMp4.absolutePath)
            audioExtractor.setDataSource(context, originalVideoUri, null)

            val videoTrack = findTrack(videoExtractor, "video/")
                ?: throw IllegalArgumentException("Rendered MP4 has no video track.")
            val audioTrack = findTrack(audioExtractor, "audio/")
                ?: throw IllegalArgumentException("Original video has no audio track.")

            val videoFormat = videoExtractor.getTrackFormat(videoTrack)
            val audioFormat = audioExtractor.getTrackFormat(audioTrack)
            videoExtractor.selectTrack(videoTrack)
            audioExtractor.selectTrack(audioTrack)

            muxer = MediaMuxer(
                outputMp4.absolutePath,
                MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
            )
            val outputVideoTrack = muxer.addTrack(videoFormat)
            val outputAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            val durationUs = maxOf(
                readDurationUs(videoFormat),
                readDurationUs(audioFormat),
                1L
            )
            val buffer = ByteBuffer.allocateDirect(4 * 1024 * 1024)

            copyTrack(
                videoExtractor, muxer, outputVideoTrack, buffer,
                durationUs, 0f, 0.5f, onProgress
            )
            copyTrack(
                audioExtractor, muxer, outputAudioTrack, buffer,
                durationUs, 0.5f, 1f, onProgress
            )

            muxer.stop()
            muxerStarted = false
            completed = true
            onProgress(1f)
            return outputMp4
        } finally {
            if (muxerStarted) {
                try { muxer?.stop() } catch (_: Exception) { }
            }
            try { muxer?.release() } catch (_: Exception) { }
            try { videoExtractor.release() } catch (_: Exception) { }
            try { audioExtractor.release() } catch (_: Exception) { }
            if (!completed && outputMp4.exists()) outputMp4.delete()
        }
    }

    private fun findTrack(extractor: MediaExtractor, mimePrefix: String): Int? {
        for (index in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(index)
                .getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(mimePrefix)) return index
        }
        return null
    }

    private fun readDurationUs(format: MediaFormat): Long =
        if (format.containsKey(MediaFormat.KEY_DURATION)) {
            format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L)
        } else {
            1L
        }

    private fun copyTrack(
        extractor: MediaExtractor,
        muxer: MediaMuxer,
        muxTrack: Int,
        buffer: ByteBuffer,
        totalDurationUs: Long,
        progressStart: Float,
        progressEnd: Float,
        onProgress: (Float) -> Unit
    ) {
        val info = MediaCodec.BufferInfo()
        while (true) {
            if (cancelled.get()) {
                throw InterruptedException("Audio/video muxing cancelled.")
            }

            buffer.clear()
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize < 0) break
            require(sampleSize <= buffer.capacity()) {
                "Media sample exceeds muxer buffer capacity."
            }

            info.set(
                0,
                sampleSize,
                extractor.sampleTime.coerceAtLeast(0L),
                extractor.sampleFlags
            )
            buffer.position(0)
            buffer.limit(sampleSize)
            muxer.writeSampleData(muxTrack, buffer, info)

            val fraction = (
                info.presentationTimeUs.toFloat() / totalDurationUs.toFloat()
            ).coerceIn(0f, 1f)
            onProgress(
                progressStart + (progressEnd - progressStart) * fraction
            )

            if (!extractor.advance()) break
        }
    }
}
