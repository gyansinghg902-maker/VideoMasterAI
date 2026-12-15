package com.djgyansingh.videomasterai.player

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToLong

class FrameScrubberController(
    private val context: Context,
    private val playerController: PreviewPlayerController
) {
    private val _scrubbingPositionMs = MutableStateFlow(0L)
    val scrubbingPositionMs: StateFlow<Long> = _scrubbingPositionMs.asStateFlow()

    private val _isScrubbing = MutableStateFlow(false)
    val isScrubbing: StateFlow<Boolean> = _isScrubbing.asStateFlow()

    private var activeRetriever: MediaMetadataRetriever? = null
    private var currentUri: String? = null
    private var scrubJob: Job? = null

    fun prepareSource(uriString: String?) {
        if (uriString == currentUri) return
        releaseRetriever()
        currentUri = uriString
        if (uriString.isNullOrBlank()) return

        activeRetriever = MediaMetadataRetriever().apply {
            runCatching {
                setDataSource(context.applicationContext, Uri.parse(uriString))
            }
        }
    }

    fun onScrubStart(positionMs: Long) {
        _isScrubbing.value = true
        playerController.pause()
        onScrubMove(positionMs)
    }

    fun onScrubMove(positionMs: Long) {
        val clamped = positionMs.coerceAtLeast(0L)
        _scrubbingPositionMs.value = clamped
        playerController.seekTo(clamped)
    }

    fun onScrubEnd(finalPositionMs: Long) {
        val clamped = finalPositionMs.coerceAtLeast(0L)
        _scrubbingPositionMs.value = clamped
        playerController.seekTo(clamped)
        _isScrubbing.value = false
    }

    fun stepByFrames(
        frameDelta: Int,
        frameRate: Float = 30f,
        durationMs: Long
    ) {
        val safeFps = frameRate.coerceAtLeast(1f)
        val frameDurationMs = (1000f / safeFps).roundToLong().coerceAtLeast(1L)
        val current = playerController.state.value.currentPositionMs
        val target = (current + frameDelta * frameDurationMs).coerceIn(0L, durationMs.coerceAtLeast(0L))
        onScrubStart(target)
        onScrubEnd(target)
    }

    suspend fun extractFrameAt(
        positionMs: Long,
        targetWidth: Int = 240,
        targetHeight: Int = 135
    ): Bitmap? = withContext(Dispatchers.IO) {
        val retriever = activeRetriever ?: return@withContext null
        val timeUs = (positionMs.coerceAtLeast(0L)) * 1000L
        runCatching {
            val rawBitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST)
                ?: return@withContext null
            if (targetWidth > 0 && targetHeight > 0) {
                Bitmap.createScaledBitmap(rawBitmap, targetWidth, targetHeight, true)
            } else {
                rawBitmap
            }
        }.getOrNull()
    }

    fun cancelPendingScrub() {
        scrubJob?.cancel()
        scrubJob = null
    }

    private fun releaseRetriever() {
        runCatching { activeRetriever?.release() }
        activeRetriever = null
    }

    fun release() {
        cancelPendingScrub()
        releaseRetriever()
        currentUri = null
        _isScrubbing.value = false
    }
}
