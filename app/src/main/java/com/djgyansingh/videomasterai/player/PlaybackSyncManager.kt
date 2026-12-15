package com.djgyansingh.videomasterai.player

import com.djgyansingh.videomasterai.model.TimelineState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackSyncSnapshot(
    val timelinePositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val playbackSpeed: Float = 1.0f
)

class PlaybackSyncManager(
    private val playerController: PreviewPlayerController,
    private val scrubberController: FrameScrubberController,
    private val pollIntervalMs: Long = 33L
) {
    private val _syncSnapshot = MutableStateFlow(PlaybackSyncSnapshot())
    val syncSnapshot: StateFlow<PlaybackSyncSnapshot> = _syncSnapshot.asStateFlow()

    private var syncJob: Job? = null
    private var onTimelinePositionTick: ((Long) -> Unit)? = null

    fun startSync(
        scope: CoroutineScope,
        timelineStateProvider: () -> TimelineState,
        onPositionTick: (Long) -> Unit
    ) {
        onTimelinePositionTick = onPositionTick
        stopSync()

        syncJob = scope.launch {
            while (isActive) {
                val timeline = timelineStateProvider()
                val playerState = playerController.state.value
                val isScrubbing = scrubberController.isScrubbing.value

                val effectivePositionMs = when {
                    isScrubbing -> scrubberController.scrubbingPositionMs.value
                    playerState.isPlaying -> {
                        playerController.refreshPosition()
                        playerController.state.value.currentPositionMs
                    }
                    else -> timeline.playheadPositionMs
                }.coerceIn(0L, timeline.totalDurationMs.coerceAtLeast(0L))

                if (playerState.isPlaying && timeline.totalDurationMs > 0L && effectivePositionMs >= timeline.totalDurationMs) {
                    playerController.pause()
                    playerController.seekTo(timeline.totalDurationMs)
                    onPositionTick(timeline.totalDurationMs)
                } else if (playerState.isPlaying || isScrubbing) {
                    onPositionTick(effectivePositionMs)
                }

                _syncSnapshot.value = PlaybackSyncSnapshot(
                    timelinePositionMs = effectivePositionMs,
                    totalDurationMs = timeline.totalDurationMs,
                    isPlaying = playerState.isPlaying,
                    playbackSpeed = playerState.playbackSpeed
                )

                delay(pollIntervalMs)
            }
        }
    }

    fun seekTimelineTo(positionMs: Long, totalDurationMs: Long) {
        val clamped = positionMs.coerceIn(0L, totalDurationMs.coerceAtLeast(0L))
        playerController.seekTo(clamped)
        onTimelinePositionTick?.invoke(clamped)
        _syncSnapshot.value = _syncSnapshot.value.copy(
            timelinePositionMs = clamped,
            totalDurationMs = totalDurationMs
        )
    }

    fun stopSync() {
        syncJob?.cancel()
        syncJob = null
    }
}
