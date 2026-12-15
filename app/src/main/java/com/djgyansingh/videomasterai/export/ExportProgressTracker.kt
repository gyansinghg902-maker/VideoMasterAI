package com.djgyansingh.videomasterai.export

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.max

data class ExportTrackingSnapshot(
    val percent: Int = 0,
    val elapsedMs: Long = 0L,
    val estimatedRemainingMs: Long? = null,
    val isCompleted: Boolean = false,
    val isCancelled: Boolean = false,
    val errorMessage: String? = null
)

class ExportProgressTracker {

    private val _snapshot = MutableStateFlow(ExportTrackingSnapshot())
    val snapshot: StateFlow<ExportTrackingSnapshot> = _snapshot.asStateFlow()

    private var startTimeMs: Long = 0L

    fun reset() {
        startTimeMs = System.currentTimeMillis()
        _snapshot.value = ExportTrackingSnapshot(
            percent = 0,
            elapsedMs = 0L,
            estimatedRemainingMs = null,
            isCompleted = false,
            isCancelled = false,
            errorMessage = null
        )
    }

    fun updatePercent(rawPercent: Int) {
        if (startTimeMs == 0L) {
            startTimeMs = System.currentTimeMillis()
        }
        val clamped = rawPercent.coerceIn(0, 100)
        val elapsed = max(0L, System.currentTimeMillis() - startTimeMs)
        val remaining = if (clamped in 1..99 && elapsed > 0L) {
            val totalEstimatedMs = (elapsed.toDouble() * 100.0) / clamped.toDouble()
            max(0L, (totalEstimatedMs - elapsed).toLong())
        } else {
            null
        }

        _snapshot.value = _snapshot.value.copy(
            percent = max(_snapshot.value.percent, clamped),
            elapsedMs = elapsed,
            estimatedRemainingMs = remaining,
            isCompleted = clamped >= 100,
            isCancelled = false,
            errorMessage = null
        )
    }

    fun markCompleted() {
        val elapsed = if (startTimeMs > 0L) max(0L, System.currentTimeMillis() - startTimeMs) else _snapshot.value.elapsedMs
        _snapshot.value = ExportTrackingSnapshot(
            percent = 100,
            elapsedMs = elapsed,
            estimatedRemainingMs = 0L,
            isCompleted = true,
            isCancelled = false,
            errorMessage = null
        )
    }

    fun markCancelled() {
        val elapsed = if (startTimeMs > 0L) max(0L, System.currentTimeMillis() - startTimeMs) else _snapshot.value.elapsedMs
        _snapshot.value = _snapshot.value.copy(
            elapsedMs = elapsed,
            estimatedRemainingMs = null,
            isCancelled = true,
            errorMessage = null
        )
    }

    fun markFailed(message: String) {
        val elapsed = if (startTimeMs > 0L) max(0L, System.currentTimeMillis() - startTimeMs) else _snapshot.value.elapsedMs
        _snapshot.value = _snapshot.value.copy(
            elapsedMs = elapsed,
            estimatedRemainingMs = null,
            isCompleted = false,
            errorMessage = message
        )
    }
}
