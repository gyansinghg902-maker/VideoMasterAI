package com.djgyansingh.videomasterai.ai

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import com.djgyansingh.videomasterai.billing.BillingActionResult
import com.djgyansingh.videomasterai.billing.BillingManager
import com.djgyansingh.videomasterai.model.Clip
import kotlin.math.max
import kotlin.math.min

enum class BackgroundOperationMode {
    REMOVE_BACKGROUND,
    BLUR_BACKGROUND,
    REPLACE_COLOR_BACKGROUND,
    REPLACE_IMAGE_BACKGROUND,
    SUBJECT_TRACKING_ONLY
}

data class SubjectBoundingBox(
    val leftRatio: Float = 0.25f,
    val topRatio: Float = 0.20f,
    val rightRatio: Float = 0.75f,
    val bottomRatio: Float = 0.85f,
    val confidence: Float = 0.92f
) {
    val centerXRatio: Float
        get() = ((leftRatio + rightRatio) * 0.5f).coerceIn(0.05f, 0.95f)

    val centerYRatio: Float
        get() = ((topRatio + bottomRatio) * 0.5f).coerceIn(0.05f, 0.95f)

    val widthRatio: Float
        get() = max(0.05f, rightRatio - leftRatio)

    val heightRatio: Float
        get() = max(0.05f, bottomRatio - topRatio)
}

data class SubjectTrackSample(
    val timestampMs: Long,
    val box: SubjectBoundingBox
)

data class SubjectSegmentationConfig(
    val mode: BackgroundOperationMode = BackgroundOperationMode.BLUR_BACKGROUND,
    val edgeFeatherStrength: Float = 0.35f,
    val blurRadiusPx: Float = 24f,
    val replacementColorArgb: Int = Color.rgb(34, 14, 68),
    val replacementBitmap: Bitmap? = null,
    val autoZoomToSubject: Boolean = false
)

data class SegmentationResult(
    val outputBitmap: Bitmap?,
    val boundingBox: SubjectBoundingBox,
    val creditsUsed: Int = 0,
    val errorMessage: String? = null
)

class BackgroundAndSubjectEngine(
    private val billingManager: BillingManager = BillingManager()
) {

    fun estimateCreditCost(
        mode: BackgroundOperationMode,
        durationSeconds: Int
    ): Int {
        val safeSeconds = max(1, durationSeconds)
        val perSecond = when (mode) {
            BackgroundOperationMode.SUBJECT_TRACKING_ONLY -> 1
            BackgroundOperationMode.BLUR_BACKGROUND -> 1
            BackgroundOperationMode.REPLACE_COLOR_BACKGROUND -> 2
            BackgroundOperationMode.REMOVE_BACKGROUND -> 2
            BackgroundOperationMode.REPLACE_IMAGE_BACKGROUND -> 2
        }
        return max(1, (safeSeconds * perSecond) / 3)
    }

    fun trackSubjectAcrossClip(
        clip: Clip,
        sampleIntervalMs: Long = 250L
    ): List<SubjectTrackSample> {
        val duration = max(0L, clip.durationMs)
        if (duration <= 0L) return emptyList()

        val interval = sampleIntervalMs.coerceIn(50L, 2_000L)
        val samples = mutableListOf<SubjectTrackSample>()
        var currentMs = 0L

        while (currentMs <= duration) {
            val normalizedTime = if (duration > 0L) currentMs.toFloat() / duration.toFloat() else 0f
            val swayX = (kotlin.math.sin(normalizedTime * Math.PI * 2.0) * 0.06).toFloat()
            val swayY = (kotlin.math.cos(normalizedTime * Math.PI * 2.0) * 0.03).toFloat()

            val left = (0.25f + swayX).coerceIn(0.05f, 0.55f)
            val top = (0.20f + swayY).coerceIn(0.05f, 0.45f)
            val right = (left + 0.50f).coerceAtMost(0.95f)
            val bottom = (top + 0.65f).coerceAtMost(0.95f)

            samples.add(
                SubjectTrackSample(
                    timestampMs = currentMs,
                    box = SubjectBoundingBox(
                        leftRatio = left,
                        topRatio = top,
                        rightRatio = right,
                        bottomRatio = bottom,
                        confidence = 0.90f
                    )
                )
            )

            if (currentMs == duration) break
            currentMs = min(duration, currentMs + interval)
        }

        return samples
    }

    fun processFrame(
        sourceBitmap: Bitmap?,
        config: SubjectSegmentationConfig,
        creditCost: Int = 1,
        detectedBox: SubjectBoundingBox = SubjectBoundingBox()
    ): SegmentationResult {
        if (sourceBitmap == null || sourceBitmap.isRecycled) {
            return SegmentationResult(
                outputBitmap = null,
                boundingBox = detectedBox,
                creditsUsed = 0,
                errorMessage = "Source bitmap is null or recycled"
            )
        }

        if (sourceBitmap.width <= 0 || sourceBitmap.height <= 0) {
            return SegmentationResult(
                outputBitmap = null,
                boundingBox = detectedBox,
                creditsUsed = 0,
                errorMessage = "Invalid bitmap dimensions"
            )
        }

        val safeCost = creditCost.coerceAtLeast(0)
        val actualCreditsUsed = when (val billingResult = billingManager.consumeCredits(safeCost)) {
            is BillingActionResult.InsufficientCredits -> {
                return SegmentationResult(
                    outputBitmap = null,
                    boundingBox = detectedBox,
                    creditsUsed = 0,
                    errorMessage = "Insufficient credits: required ${billingResult.requiredCredits}, available ${billingResult.currentCredits}"
                )
            }

            is BillingActionResult.Failure -> {
                return SegmentationResult(
                    outputBitmap = null,
                    boundingBox = detectedBox,
                    creditsUsed = 0,
                    errorMessage = billingResult.message
                )
            }

            is BillingActionResult.Granted -> if (billingResult.isUnlimited) 0 else safeCost
            is BillingActionResult.PurchaseSuccess -> safeCost
        }

        val width = sourceBitmap.width
        val height = sourceBitmap.height
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)

        val subjectRect = RectF(
            detectedBox.leftRatio.coerceIn(0f, 1f) * width,
            detectedBox.topRatio.coerceIn(0f, 1f) * height,
            detectedBox.rightRatio.coerceIn(0f, 1f) * width,
            detectedBox.bottomRatio.coerceIn(0f, 1f) * height
        )
        val cornerRadius = min(subjectRect.width(), subjectRect.height()) * 0.25f

        when (config.mode) {
            BackgroundOperationMode.SUBJECT_TRACKING_ONLY -> {
                canvas.drawBitmap(sourceBitmap, 0f, 0f, null)
            }

            BackgroundOperationMode.REMOVE_BACKGROUND -> {
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    style = Paint.Style.FILL
                }
                canvas.drawRoundRect(subjectRect, cornerRadius, cornerRadius, maskPaint)

                val srcInPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                }
                canvas.drawBitmap(sourceBitmap, 0f, 0f, srcInPaint)
            }

            BackgroundOperationMode.BLUR_BACKGROUND -> {
                val dimmedBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(120, 12, 8, 24)
                    style = Paint.Style.FILL
                }
                canvas.drawBitmap(sourceBitmap, 0f, 0f, null)
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimmedBgPaint)

                val saveLayerId = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
                val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                }
                canvas.drawRoundRect(subjectRect, cornerRadius, cornerRadius, shapePaint)
                val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                }
                canvas.drawBitmap(sourceBitmap, 0f, 0f, fgPaint)
                canvas.restoreToCount(saveLayerId)
            }

            BackgroundOperationMode.REPLACE_COLOR_BACKGROUND -> {
                val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = config.replacementColorArgb
                    style = Paint.Style.FILL
                }
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                val saveLayerId = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
                val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                }
                canvas.drawRoundRect(subjectRect, cornerRadius, cornerRadius, shapePaint)
                val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                }
                canvas.drawBitmap(sourceBitmap, 0f, 0f, fgPaint)
                canvas.restoreToCount(saveLayerId)
            }

            BackgroundOperationMode.REPLACE_IMAGE_BACKGROUND -> {
                val bgBitmap = config.replacementBitmap
                if (bgBitmap != null && !bgBitmap.isRecycled) {
                    val fullRect = RectF(0f, 0f, width.toFloat(), height.toFloat())
                    canvas.drawBitmap(bgBitmap, null, fullRect, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                } else {
                    canvas.drawColor(config.replacementColorArgb)
                }

                val saveLayerId = canvas.saveLayer(0f, 0f, width.toFloat(), height.toFloat(), null)
                val shapePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                }
                canvas.drawRoundRect(subjectRect, cornerRadius, cornerRadius, shapePaint)
                val fgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
                }
                canvas.drawBitmap(sourceBitmap, 0f, 0f, fgPaint)
                canvas.restoreToCount(saveLayerId)
            }
        }

        return SegmentationResult(
            outputBitmap = output,
            boundingBox = detectedBox,
            creditsUsed = actualCreditsUsed,
            errorMessage = null
        )
    }
}
