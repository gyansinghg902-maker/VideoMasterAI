package com.djgyansingh.videomasterai.ai

/** Current state of a video background-removal export operation. */
data class VideoBackgroundRemovalExportProgress(
    val processedFrames: Int = 0,
    val totalFrames: Int = 0,
    val status: Status = Status.IDLE,
    val message: String = ""
) {
    enum class Status {
        IDLE,
        PREPARING,
        PROCESSING,
        ENCODING,
        COMPLETED,
        CANCELLED,
        FAILED
    }

    init {
        require(processedFrames >= 0) { "processedFrames cannot be negative." }
        require(totalFrames >= 0) { "totalFrames cannot be negative." }
        require(totalFrames == 0 || processedFrames <= totalFrames) {
            "processedFrames cannot exceed totalFrames."
        }
    }

    /** Progress percentage in the inclusive range 0..100. */
    val percent: Int
        get() = when {
            status == Status.COMPLETED -> 100
            totalFrames <= 0 -> 0
            else -> ((processedFrames.toDouble() / totalFrames.toDouble()) * 100.0)
                .toInt().coerceIn(0, 99)
        }

    val isFinished: Boolean
        get() = status == Status.COMPLETED ||
            status == Status.CANCELLED ||
            status == Status.FAILED

    val canCancel: Boolean
        get() = status == Status.PREPARING ||
            status == Status.PROCESSING ||
            status == Status.ENCODING

    companion object {
        fun preparing(totalFrames: Int) = VideoBackgroundRemovalExportProgress(
            processedFrames = 0,
            totalFrames = totalFrames.coerceAtLeast(0),
            status = Status.PREPARING,
            message = "Preparing background removal..."
        )

        fun processing(processedFrames: Int, totalFrames: Int) =
            VideoBackgroundRemovalExportProgress(
                processedFrames = processedFrames.coerceAtLeast(0),
                totalFrames = totalFrames.coerceAtLeast(0),
                status = Status.PROCESSING,
                message = "Removing video background..."
            )

        fun encoding(processedFrames: Int, totalFrames: Int) =
            VideoBackgroundRemovalExportProgress(
                processedFrames = processedFrames.coerceAtLeast(0),
                totalFrames = totalFrames.coerceAtLeast(0),
                status = Status.ENCODING,
                message = "Preparing output video..."
            )

        fun completed(totalFrames: Int) = VideoBackgroundRemovalExportProgress(
            processedFrames = totalFrames.coerceAtLeast(0),
            totalFrames = totalFrames.coerceAtLeast(0),
            status = Status.COMPLETED,
            message = "Export completed."
        )

        fun cancelled(processedFrames: Int, totalFrames: Int) =
            VideoBackgroundRemovalExportProgress(
                processedFrames = processedFrames.coerceAtLeast(0)
                    .coerceAtMost(totalFrames.coerceAtLeast(0)),
                totalFrames = totalFrames.coerceAtLeast(0),
                status = Status.CANCELLED,
                message = "Export cancelled."
            )

        fun failed(processedFrames: Int, totalFrames: Int, reason: String) =
            VideoBackgroundRemovalExportProgress(
                processedFrames = processedFrames.coerceAtLeast(0)
                    .coerceAtMost(totalFrames.coerceAtLeast(0)),
                totalFrames = totalFrames.coerceAtLeast(0),
                status = Status.FAILED,
                message = reason.ifBlank { "Export failed." }
            )
    }
}
