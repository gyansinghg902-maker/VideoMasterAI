package com.djgyansingh.videomasterai.ai

/**
 * Immutable, validated description of a background-removal export job.
 * This class plans frame processing; it does not encode or write an MP4.
 */
data class VideoBackgroundRemovalExportPlan(
    val durationMs: Long,
    val sourceWidth: Int,
    val sourceHeight: Int,
    val outputWidth: Int,
    val outputHeight: Int,
    val frameIntervalMs: Long,
    val outputFrameRate: Int,
    val expectedProcessedFrameCount: Int,
    val expectedOutputFrameCount: Int,
    val settings: VideoBackgroundRemovalExportSettings
) {
    companion object {
        /** Build a plan from source metadata and the user's export settings. */
        fun create(
            durationMs: Long,
            sourceWidth: Int,
            sourceHeight: Int,
            settings: VideoBackgroundRemovalExportSettings
        ): VideoBackgroundRemovalExportPlan {
            require(durationMs > 0L) { "Video duration must be greater than zero." }
            require(sourceWidth > 0 && sourceHeight > 0) {
                "Source video dimensions are invalid."
            }

            val (outputWidth, outputHeight) =
                settings.resolveOutputSize(sourceWidth, sourceHeight)

            val processedFrames = ceilDiv(durationMs, settings.frameIntervalMs)
            val outputFrames = ceilDiv(durationMs, 1_000L / settings.outputFrameRate)

            require(processedFrames in 1L..Int.MAX_VALUE.toLong()) {
                "Video is too long for the requested frame interval."
            }
            require(outputFrames in 1L..Int.MAX_VALUE.toLong()) {
                "Expected output frame count is too large."
            }

            return VideoBackgroundRemovalExportPlan(
                durationMs = durationMs,
                sourceWidth = sourceWidth,
                sourceHeight = sourceHeight,
                outputWidth = outputWidth,
                outputHeight = outputHeight,
                frameIntervalMs = settings.frameIntervalMs,
                outputFrameRate = settings.outputFrameRate,
                expectedProcessedFrameCount = processedFrames.toInt(),
                expectedOutputFrameCount = outputFrames.toInt(),
                settings = settings
            )
        }

        private fun ceilDiv(value: Long, divisor: Long): Long {
            require(value >= 0L && divisor > 0L)
            return value / divisor + if (value % divisor == 0L) 0L else 1L
        }
    }

    /** Timestamp in milliseconds for a processed source frame, or null when out of range. */
    fun processedFrameTimestamp(index: Int): Long? {
        if (index !in 0 until expectedProcessedFrameCount) return null
        val timestamp = index.toLong() * frameIntervalMs
        return timestamp.takeIf { it < durationMs }
    }
}
