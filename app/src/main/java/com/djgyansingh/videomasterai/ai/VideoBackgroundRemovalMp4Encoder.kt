package com.djgyansingh.videomasterai.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.Closeable
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Encodes already-processed frames into an H.264 MP4 file.
 * Transparent pixels are composited onto [backgroundColor], because standard
 * H.264 MP4 output does not preserve alpha. This encoder does not copy source
 * audio; audio muxing must be implemented as a separate stage.
 */
class VideoBackgroundRemovalMp4Encoder(
    private val width: Int,
    private val height: Int,
    private val frameRate: Int = 30,
    private val bitRate: Int = 8_000_000,
    private val backgroundColor: Int = Color.BLACK
) : Closeable {

    private val cancelled = AtomicBoolean(false)
    private var codec: MediaCodec? = null
    private var muxer: MediaMuxer? = null
    private var muxerStarted = false
    private var trackIndex = -1
    private var released = false

    init {
        require(width > 0 && height > 0 && width % 2 == 0 && height % 2 == 0) {
            "H.264 output width and height must be positive even numbers."
        }
        require(frameRate in 1..60) { "Frame rate must be between 1 and 60 fps." }
        require(bitRate > 0) { "Bitrate must be positive." }
    }

    /** Cancel the current encoding operation. */
    fun cancel() {
        cancelled.set(true)
    }

    /**
     * Encode PNG files in presentation order. Returns the output MP4 file.
     * The caller retains ownership of [pngFrames].
     */
    @Synchronized
    fun encodePngFrames(
        pngFrames: List<File>,
        outputFile: File,
        onProgress: (completedFrames: Int, totalFrames: Int) -> Unit = { _, _ -> }
    ): File {
        check(!released) { "Encoder has already been closed." }
        require(pngFrames.isNotEmpty()) { "No PNG frames were supplied." }
        require(pngFrames.all { it.isFile && it.canRead() }) {
            "One or more input PNG frames are missing or unreadable."
        }
        require(outputFile.extension.equals("mp4", ignoreCase = true)) {
            "Output file must have an .mp4 extension."
        }
        outputFile.parentFile?.let {
            require(it.exists() || it.mkdirs()) { "Could not create output directory." }
        }
        if (outputFile.exists()) require(outputFile.delete()) { "Could not replace existing output file." }

        cancelled.set(false)
        var successful = false
        try {
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, bitRate)
                setInteger(MediaFormat.KEY_FRAME_RATE, frameRate)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC).also {
                it.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                it.start()
            }
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val info = MediaCodec.BufferInfo()
            var inputIndex = 0
            var inputDone = false
            var outputDone = false

            while (!outputDone) {
                check(!cancelled.get()) { "MP4 encoding cancelled." }

                if (!inputDone) {
                    val index = codec!!.dequeueInputBuffer(10_000)
                    if (index >= 0) {
                        val input = codec!!.getInputBuffer(index)
                            ?: error("Encoder input buffer is unavailable.")
                        if (inputIndex < pngFrames.size) {
                            val bitmap = android.graphics.BitmapFactory.decodeFile(
                                pngFrames[inputIndex].absolutePath
                            ) ?: error("Could not decode frame ${pngFrames[inputIndex].name}.")
                            val frame = try {
                                compositeAndScale(bitmap)
                            } finally {
                                bitmap.recycle()
                            }
                            try {
                                val yuv = bitmapToNv12(frame)
                                check(yuv.size <= input.capacity()) {
                                    "Frame exceeds encoder input buffer capacity."
                                }
                                input.clear()
                                input.put(yuv)
                                val ptsUs = inputIndex.toLong() * 1_000_000L / frameRate
                                codec!!.queueInputBuffer(index, 0, yuv.size, ptsUs, 0)
                            } finally {
                                frame.recycle()
                            }
                            inputIndex++
                            onProgress(inputIndex, pngFrames.size)
                        } else {
                            codec!!.queueInputBuffer(
                                index, 0, 0,
                                pngFrames.size.toLong() * 1_000_000L / frameRate,
                                MediaCodec.BUFFER_FLAG_END_OF_STREAM
                            )
                            inputDone = true
                        }
                    }
                }

                val outputIndex = codec!!.dequeueOutputBuffer(info, 10_000)
                when {
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        check(!muxerStarted) { "Encoder output format changed more than once." }
                        trackIndex = muxer!!.addTrack(codec!!.outputFormat)
                        muxer!!.start()
                        muxerStarted = true
                    }
                    outputIndex >= 0 -> {
                        val outputBuffer = codec!!.getOutputBuffer(outputIndex)
                            ?: error("Encoder output buffer is unavailable.")
                        if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
                            info.size = 0
                        }
                        if (info.size > 0) {
                            check(muxerStarted) { "Muxer has not started." }
                            outputBuffer.position(info.offset)
                            outputBuffer.limit(info.offset + info.size)
                            muxer!!.writeSampleData(trackIndex, outputBuffer, info)
                        }
                        val eos = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                        codec!!.releaseOutputBuffer(outputIndex, false)
                        if (eos) outputDone = true
                    }
                }
            }
            successful = true
            return outputFile
        } finally {
            releaseCodecAndMuxer()
            if (!successful) outputFile.delete()
        }
    }

    private fun compositeAndScale(source: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(backgroundColor)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val sourceRect = centerCropRect(source.width, source.height, width, height)
        canvas.drawBitmap(source, sourceRect, Rect(0, 0, width, height), paint)
        return output
    }

    private fun centerCropRect(sw: Int, sh: Int, tw: Int, th: Int): Rect {
        val sourceRatio = sw.toFloat() / sh
        val targetRatio = tw.toFloat() / th
        return if (sourceRatio > targetRatio) {
            val cropWidth = (sh * targetRatio).toInt().coerceAtLeast(1)
            val left = (sw - cropWidth) / 2
            Rect(left, 0, left + cropWidth, sh)
        } else {
            val cropHeight = (sw / targetRatio).toInt().coerceAtLeast(1)
            val top = (sh - cropHeight) / 2
            Rect(0, top, sw, top + cropHeight)
        }
    }

    /** Converts opaque ARGB pixels to NV12 (Y + interleaved U/V) for flexible 4:2:0 input. */
    private fun bitmapToNv12(bitmap: Bitmap): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)
        val output = ByteArray(w * h * 3 / 2)
        var yIndex = 0
        var uvIndex = w * h
        for (row in 0 until h) {
            for (col in 0 until w) {
                val color = pixels[row * w + col]
                val r = (color shr 16) and 0xff
                val g = (color shr 8) and 0xff
                val b = color and 0xff
                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                output[yIndex++] = y.coerceIn(0, 255).toByte()
                if (row % 2 == 0 && col % 2 == 0) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    output[uvIndex++] = u.coerceIn(0, 255).toByte()
                    output[uvIndex++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return output
    }

    private fun releaseCodecAndMuxer() {
        try { codec?.stop() } catch (_: Exception) { }
        try { codec?.release() } catch (_: Exception) { }
        codec = null
        if (muxerStarted) {
            try { muxer?.stop() } catch (_: Exception) { }
        }
        try { muxer?.release() } catch (_: Exception) { }
        muxer = null
        muxerStarted = false
    }

    override fun close() {
        if (!released) {
            released = true
            cancel()
            releaseCodecAndMuxer()
        }
    }
}
