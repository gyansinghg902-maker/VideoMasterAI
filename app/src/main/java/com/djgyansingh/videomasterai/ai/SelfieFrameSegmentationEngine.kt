package com.djgyansingh.videomasterai.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions

/**
 * ML Kit selfie segmentation for a single decoded video frame or bitmap.
 * This is a real per-frame segmentation primitive; a video export pipeline
 * must call it for frames and encode the resulting frames separately.
 */
class SelfieFrameSegmentationEngine {
    private val options = SelfieSegmenterOptions.Builder()
        .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
        .enableRawSizeMask()
        .build()
    private val segmenter = Segmentation.getClient(options)

    fun processFrame(
        source: Bitmap,
        confidenceThreshold: Float = 0.45f,
        onSuccess: (Bitmap) -> Unit,
        onFailure: (Exception) -> Unit
    ) {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) {
            onFailure(IllegalArgumentException("Invalid source frame"))
            return
        }

        val input = InputImage.fromBitmap(source, 0)
        segmenter.process(input)
            .addOnSuccessListener { mask ->
                try {
                    val maskWidth = mask.width
                    val maskHeight = mask.height
                    val confidence = mask.buffer
                    confidence.rewind()
                    val alpha = ByteArray(maskWidth * maskHeight)
                    for (i in alpha.indices) {
                        val probability = confidence.float
                        alpha[i] = if (probability >= confidenceThreshold.coerceIn(0f, 1f)) {
                            0xFF.toByte()
                        } else 0
                    }

                    val maskBitmap = Bitmap.createBitmap(maskWidth, maskHeight, Bitmap.Config.ALPHA_8)
                    maskBitmap.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(alpha))
                    val scaledMask = Bitmap.createScaledBitmap(maskBitmap, source.width, source.height, true)
                    maskBitmap.recycle()

                    val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(output)
                    canvas.drawBitmap(source, 0f, 0f, null)
                    val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    }
                    canvas.drawBitmap(scaledMask, 0f, 0f, maskPaint)
                    scaledMask.recycle()
                    onSuccess(output)
                } catch (error: Exception) {
                    onFailure(error)
                }
            }
            .addOnFailureListener(onFailure)
    }

    fun close() {
        segmenter.close()
    }
}
