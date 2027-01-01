package com.djgyansingh.videomasterai.ai

import android.graphics.Bitmap
import androidx.annotation.WorkerThread
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import java.io.Closeable
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Processes one decoded video frame at a time and returns a transparent PNG-ready bitmap.
 * The caller is responsible for decoding frames, encoding the output video and preserving audio.
 * Use this class from a background dispatcher and call close() when processing has finished.
 */
class VideoFrameSegmentationProcessor(
    private val confidenceThreshold: Float = 0.55f
) : Closeable {

    private val segmenter: Segmenter
    @Volatile private var closed = false

    init {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
        segmenter = Segmentation.getClient(options)
    }

    /** Processes exactly one decoded frame. The input bitmap is not modified or recycled. */
    @WorkerThread
    suspend fun processFrame(frame: Bitmap): Bitmap {
        check(!closed) { "Segmentation processor is closed." }
        require(!frame.isRecycled) { "Input frame has already been recycled." }
        require(frame.width > 0 && frame.height > 0) { "Invalid frame dimensions." }

        val image = InputImage.fromBitmap(frame, 0)
        val mask = suspendCancellableCoroutine { continuation ->
            segmenter.process(image)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) continuation.resume(result)
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
        }

        val maskWidth = mask.width
        val maskHeight = mask.height
        val confidence: FloatBuffer =
    mask.buffer.duplicate()
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        require(maskWidth > 0 && maskHeight > 0) { "ML Kit returned an empty segmentation mask." }
        require(confidence.remaining() >= maskWidth * maskHeight) {
            "ML Kit returned an incomplete segmentation mask."
        }

        val values = FloatArray(maskWidth * maskHeight)
        confidence.rewind()
        confidence.get(values)

        val sourcePixels = IntArray(frame.width * frame.height)
        frame.getPixels(sourcePixels, 0, frame.width, 0, 0, frame.width, frame.height)

        val threshold = confidenceThreshold.coerceIn(0f, 1f)
        for (y in 0 until frame.height) {
            val maskY = ((y.toFloat() / frame.height) * maskHeight)
                .toInt().coerceIn(0, maskHeight - 1)
            for (x in 0 until frame.width) {
                val maskX = ((x.toFloat() / frame.width) * maskWidth)
                    .toInt().coerceIn(0, maskWidth - 1)
                val personConfidence = values[maskY * maskWidth + maskX]
                    .coerceIn(0f, 1f)
                val oldPixel = sourcePixels[y * frame.width + x]
                val oldAlpha = (oldPixel ushr 24) and 0xFF
                val newAlpha = if (personConfidence >= threshold) oldAlpha else 0
                sourcePixels[y * frame.width + x] =
                    (newAlpha shl 24) or (oldPixel and 0x00FFFFFF)
            }
        }

        return Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888).also {
            it.setPixels(sourcePixels, 0, frame.width, 0, 0, frame.width, frame.height)
        }
    }

    override fun close() {
        if (!closed) {
            closed = true
            segmenter.close()
        }
    }
}
