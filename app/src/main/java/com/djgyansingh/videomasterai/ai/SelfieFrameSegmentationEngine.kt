package com.djgyansingh.videomasterai.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions

/** ML Kit selfie segmentation for one decoded video frame or bitmap. */
class SelfieFrameSegmentationEngine {
    private val segmenter = Segmentation.getClient(
        SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .enableRawSizeMask()
            .build()
    )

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
        segmenter.process(InputImage.fromBitmap(source, 0))
            .addOnSuccessListener { mask ->
                try {
                    val buffer = mask.buffer.apply { rewind() }
                    val alpha = ByteArray(mask.width * mask.height)
                    for (i in alpha.indices) {
                        alpha[i] = if (buffer.float >= confidenceThreshold.coerceIn(0f, 1f)) 0xFF.toByte() else 0
                    }
                    val maskBitmap = Bitmap.createBitmap(mask.width, mask.height, Bitmap.Config.ALPHA_8)
                    maskBitmap.copyPixelsFromBuffer(java.nio.ByteBuffer.wrap(alpha))
                    val scaledMask = Bitmap.createScaledBitmap(maskBitmap, source.width, source.height, true)
                    maskBitmap.recycle()
                    val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(output)
                    canvas.drawBitmap(source, 0f, 0f, null)
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    }
                    canvas.drawBitmap(scaledMask, 0f, 0f, paint)
                    scaledMask.recycle()
                    onSuccess(output)
                } catch (error: Exception) {
                    onFailure(error)
                }
            }
            .addOnFailureListener(onFailure)
    }

    fun close() = segmenter.close()
}
