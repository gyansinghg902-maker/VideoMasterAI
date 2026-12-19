
package com.djgyansingh.videomasterai.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import com.djgyansingh.videomasterai.billing.BillingActionResult
import com.djgyansingh.videomasterai.billing.BillingManager
import com.djgyansingh.videomasterai.model.TimelineClip
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

enum class CutBackgroundMode {
    TRANSPARENT,
    SOLID_COLOR,
    REPLACE_IMAGE
}

data class CutBackgroundConfig(
    val enabledOnCut: Boolean = true,
    val mode: CutBackgroundMode = CutBackgroundMode.TRANSPARENT,
    val solidColorArgb: Int = Color.rgb(18, 10, 32),
    val replacementBitmap: Bitmap? = null,
    val edgeSoftness: Float = 0.25f,
    val creditCostPerCut: Int = 1
)

data class CutBackgroundResult(
    val updatedClips: List<TimelineClip>,
    val cutSegmentId: String?,
    val backgroundRemoved: Boolean,
    val creditsCharged: Int,
    val message: String
)

class CutBackgroundRemovalEngine(
    private val billingManager: BillingManager = BillingManager()
) {

    fun splitAndRemoveBackground(
        clips: List<TimelineClip>,
        playheadMs: Long,
        config: CutBackgroundConfig = CutBackgroundConfig()
    ): CutBackgroundResult {

        val splitClips = splitClipsInternal(clips, playheadMs)

        if (splitClips.size <= clips.size) {
            return CutBackgroundResult(
                updatedClips = clips,
                cutSegmentId = null,
                backgroundRemoved = false,
                creditsCharged = 0,
                message = "इस पोजीशन पर कट नहीं लग सका।"
            )
        }

        val originalIds = clips.map { original -> original.id }

        val targetClip = splitClips.firstOrNull {
            it.id !in originalIds
        } ?: splitClips.last()

        if (!config.enabledOnCut) {
            return CutBackgroundResult(
                updatedClips = splitClips,
                cutSegmentId = targetClip.id,
                backgroundRemoved = false,
                creditsCharged = 0,
                message = "कट लग गया (बैकग्राउंड रिमूवल ऑफ़ था)।"
            )
        }

        val safeCost = config.creditCostPerCut.coerceAtLeast(0)

        val chargedCredits = when (
            val billing = billingManager.consumeCredits(safeCost)
        ) {
            is BillingActionResult.InsufficientCredits -> {
                return CutBackgroundResult(
                    updatedClips = splitClips,
                    cutSegmentId = targetClip.id,
                    backgroundRemoved = false,
                    creditsCharged = 0,
                    message = "कट लग गया, लेकिन क्रेडिट कम हैं (${billing.currentCredits}/${billing.requiredCredits})।"
                )
            }

            is BillingActionResult.Failure -> {
                return CutBackgroundResult(
                    updatedClips = splitClips,
                    cutSegmentId = targetClip.id,
                    backgroundRemoved = false,
                    creditsCharged = 0,
                    message = billing.message
                )
            }

            is BillingActionResult.Granted ->
                if (billing.isUnlimited) 0 else safeCost

            is BillingActionResult.PurchaseSuccess -> safeCost
        }

        return CutBackgroundResult(
            updatedClips = splitClips,
            cutSegmentId = targetClip.id,
            backgroundRemoved = true,
            creditsCharged = chargedCredits,
            message = "कट पर बैकग्राउंड रिमूव लागू हो गया।"
        )
    }

    fun removeBackgroundFromFrame(
        source: Bitmap?,
        config: CutBackgroundConfig = CutBackgroundConfig()
    ): Bitmap? {

        if (
            source == null ||
            source.isRecycled ||
            source.width <= 0 ||
            source.height <= 0
        ) {
            return null
        }

        val width = source.width
        val height = source.height

        val pixels = IntArray(width * height)

        source.getPixels(
            pixels,
            0,
            width,
            0,
            0,
            width,
            height
        )

        val edgeSamples = listOf(
            pixels[0],
            pixels[width - 1],
            pixels[(height - 1) * width],
            pixels[height * width - 1]
        )

        val bgR = edgeSamples.map {
            Color.red(it)
        }.average().toFloat() / 255f

        val bgG = edgeSamples.map {
            Color.green(it)
        }.average().toFloat() / 255f

        val bgB = edgeSamples.map {
            Color.blue(it)
        }.average().toFloat() / 255f

        val threshold = (
            0.20f +
                config.edgeSoftness.coerceIn(0f, 1f) * 0.25f
            ).coerceIn(0.12f, 0.55f)

        val feather = max(
            0.04f,
            config.edgeSoftness.coerceIn(0.05f, 0.5f)
        )

        val maxColorDist = sqrt(3.0).toFloat()

        for (i in pixels.indices) {

            val px = pixels[i]
            val alpha = Color.alpha(px)

            if (alpha == 0) continue

            val r = Color.red(px) / 255f
            val g = Color.green(px) / 255f
            val b = Color.blue(px) / 255f

            val dr = r - bgR
            val dg = g - bgG
            val db = b - bgB

            val dist = sqrt(
                (dr * dr + dg * dg + db * db).toDouble()
            ).toFloat() / maxColorDist

            if (dist < threshold) {

                pixels[i] = Color.argb(
                    0,
                    Color.red(px),
                    Color.green(px),
                    Color.blue(px)
                )

            } else if (dist < threshold + feather) {

                val factor = (
                    (dist - threshold) / feather
                    ).coerceIn(0f, 1f)

                val newAlpha = (
                    alpha * factor
                    ).toInt().coerceIn(0, 255)

                pixels[i] = Color.argb(
                    newAlpha,
                    Color.red(px),
                    Color.green(px),
                    Color.blue(px)
                )
            }
        }

        val cutout = Bitmap.createBitmap(
            width,
            height,
            Bitmap.Config.ARGB_8888
        )

        cutout.setPixels(
            pixels,
            0,
            width,
            0,
            0,
            width,
            height
        )

        return when (config.mode) {

            CutBackgroundMode.TRANSPARENT -> cutout

            CutBackgroundMode.SOLID_COLOR -> {

                val out = Bitmap.createBitmap(
                    width,
                    height,
                    Bitmap.Config.ARGB_8888
                )

                val canvas = Canvas(out)

                canvas.drawColor(config.solidColorArgb)

                canvas.drawBitmap(
                    cutout,
                    0f,
                    0f,
                    Paint(
                        Paint.ANTI_ALIAS_FLAG or
                            Paint.FILTER_BITMAP_FLAG
                    )
                )

                cutout.recycle()
                out
            }

            CutBackgroundMode.REPLACE_IMAGE -> {

                val bgBitmap = config.replacementBitmap

                if (bgBitmap != null && !bgBitmap.isRecycled) {

                    val out = Bitmap.createBitmap(
                        width,
                        height,
                        Bitmap.Config.ARGB_8888
                    )

                    val canvas = Canvas(out)

                    canvas.drawBitmap(
                        bgBitmap,
                        Rect(
                            0,
                            0,
                            bgBitmap.width,
                            bgBitmap.height
                        ),
                        Rect(0, 0, width, height),
                        Paint(
                            Paint.ANTI_ALIAS_FLAG or
                                Paint.FILTER_BITMAP_FLAG
                        )
                    )

                    canvas.drawBitmap(
                        cutout,
                        0f,
                        0f,
                        Paint(
                            Paint.ANTI_ALIAS_FLAG or
                                Paint.FILTER_BITMAP_FLAG
                        )
                    )

                    cutout.recycle()
                    out

                } else {
                    cutout
                }
            }
        }
    }

    private fun splitClipsInternal(
        clips: List<TimelineClip>,
        playheadMs: Long
    ): List<TimelineClip> {

        if (clips.isEmpty() || playheadMs <= 0L) {
            return clips
        }

        var cursorMs = 0L

        val output = ArrayList<TimelineClip>(clips.size + 1)

        var didSplit = false

        for (clip in clips) {

            val safeSpeed = clip.speed.coerceIn(0.25f, 4.0f)

            val rawDuration = max(
                0L,
                clip.endMs - clip.startMs
            )

            val effectiveDuration = (
                rawDuration / safeSpeed
                ).toLong()

            val clipStart = cursorMs
            val clipEnd = cursorMs + effectiveDuration

            if (
                !didSplit &&
                playheadMs > clipStart + 150L &&
                playheadMs < clipEnd - 150L
            ) {

                val offsetMs = playheadMs - clipStart

                val splitSourceMs = (
                    clip.startMs +
                        (offsetMs * safeSpeed).toLong()
                    ).coerceIn(
                        clip.startMs + 50L,
                        clip.endMs - 50L
                    )

                output.add(
                    clip.copy(endMs = splitSourceMs)
                )

                output.add(
                    clip.copy(
                        id = UUID.randomUUID().toString(),
                        startMs = splitSourceMs
                    )
                )

                didSplit = true

            } else {
                output.add(clip)
            }

            cursorMs = clipEnd
        }

        return if (
            didSplit &&
            abs(output.size - clips.size) == 1
        ) {
            output
        } else {
            clips
        }
    }
}
