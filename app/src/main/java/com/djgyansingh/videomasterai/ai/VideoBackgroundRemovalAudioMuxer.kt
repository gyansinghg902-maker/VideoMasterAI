package com.djgyansingh.videomasterai.ai

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/** Copies the rendered video track and original source audio track into one MP4. */
class VideoBackgroundRemovalAudioMuxer(private val context: Context) {
    private val cancelled = AtomicBoolean(false)

    fun cancel() { cancelled.set(true) }

    /**
     * The silent MP4 must already contain a valid video track. The source URI
     * supplies the original audio track. Existing output is replaced.
     */
    @Throws(Exception::class)
    fun muxOriginalAudio(
        silentVideoMp4: File,
        originalVideoUri: Uri,
        outputMp4: File,
        onProgress: (Float) -> Unit = {}
    ): File {
        require(silentVideoMp4.isFile && silentVideoMp4.length() > 0L) {
            "Silent rendered MP4 does not exist or is empty"
        }
        cancelled.set(false)
        outputMp4.parentFile?.mkdirs()
        if (outputMp4.exists() && !outputMp4.delete()) {
            throw IllegalStateException("Cannot replace output MP4")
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
                ?: throw IllegalArgumentException("Rendered MP4 has no video track")
            val audioTrack = findTrack(audioExtractor, "audio/")
                ?: throw IllegalArgumentException("Original video has no audio track")
            val videoFormat = videoExtractor.getTrackFormat(videoTrack)
            val audioFormat = audioExtractor.getTrackFormat(audioTrack)
            videoExtractor.selectTrack(videoTrack)
            audioExtractor.selectTrack(audioTrack)

            muxer = MediaMuxer(outputMp4.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val muxVideoTrack = muxer.addTrack(videoFormat)
            val muxAudioTrack = muxer.addTrack(audioFormat)
            muxer.start()
            muxerStarted = true

            val durationUs = maxOf(durationUs(videoFormat), durationUs(audioFormat), 1L)
            val buffer = ByteBuffer.allocateDirect(2 * 1024 * 1024)
            copyTrack(videoExtractor, muxer, muxVideoTrack, buffer, durationUs, 0f, 0.5f, onProgress)
            copyTrack(audioExtractor, muxer, muxAudioTrack, buffer, durationUs, 0.5f, 1f, onProgress)
            muxer.stop()
            muxerStarted = false
            completed = true
            onProgress(1f)
            return outputMp4
        } finally {
            if (muxerStarted) try { muxer?.stop() } catch (_: Exception) { }
            try { muxer?.release() } catch (_: Exception) { }
            videoExtractor.release()
            audioExtractor.release()
            if (!completed && outputMp4.exists()) outputMp4.delete()
        }
    }

    private fun findTrack(extractor: MediaExtractor, prefix: String): Int? {
        for (i in 0 until extractor.trackCount) {
            val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
            if (mime.startsWith(prefix)) return i
        }
        return null
    }

    private fun durationUs(format: MediaFormat): Long =
        if (format.containsKey(MediaFormat.KEY_DURATION))
            format.getLong(MediaFormat.KEY_DURATION).coerceAtLeast(1L) else 1L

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
        val info = MediaMuxer.BufferInfo()
        while (true) {
            if (cancelled.get()) throw InterruptedException("Audio muxing cancelled")
            buffer.clear()
            val size = extractor.readSampleData(buffer, 0)
            if (size < 0) break
            if (size > buffer.capacity()) throw IllegalStateException("Media sample exceeds buffer capacity")
            info.offset = 0
            info.size = size
            info.presentationTimeUs = extractor.sampleTime.coerceAtLeast(0L)
            info.flags = extractor.sampleFlags
            buffer.position(0)
            buffer.limit(size)
            muxer.writeSampleData(muxTrack, buffer, info)
            val fraction = (info.presentationTimeUs.toFloat() / totalDurationUs).coerceIn(0f, 1f)
            onProgress(progressStart + (progressEnd - progressStart) * fraction)
            if (!extractor.advance()) break
        }
    }
}
