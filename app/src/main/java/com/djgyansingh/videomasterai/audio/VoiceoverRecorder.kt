package com.djgyansingh.videomasterai.audio

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.UUID

enum class RecordingStatus {
    IDLE,
    RECORDING,
    PAUSED,
    COMPLETED,
    ERROR
}

data class VoiceoverRecordingState(
    val status: RecordingStatus = RecordingStatus.IDLE,
    val outputFilePath: String? = null,
    val durationMs: Long = 0L,
    val errorMessage: String? = null
)

class VoiceoverRecorder(
    private val context: Context
) {

    private val _recordingState = MutableStateFlow(VoiceoverRecordingState())
    val recordingState: StateFlow<VoiceoverRecordingState> = _recordingState.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var startTimestampMs: Long = 0L
    private var accumulatedDurationMs: Long = 0L
    private var currentOutputFile: File? = null

    fun startRecording(
        targetStartPositionMs: Long = 0L,
        outputDir: File = File(context.cacheDir, "voiceovers")
    ): VoiceoverRecordingState {
        stopAndReleaseInternal(markCompleted = false)

        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }

        val fileName = "vo_${targetStartPositionMs}_${UUID.randomUUID()}.m4a"
        val outFile = File(outputDir, fileName)
        currentOutputFile = outFile

        return try {
            @Suppress("DEPRECATION")
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context.applicationContext)
            } else {
                MediaRecorder()
            }

            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(128_000)
                setAudioSamplingRate(44_100)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }

            recorder = mediaRecorder
            startTimestampMs = System.currentTimeMillis()
            accumulatedDurationMs = 0L

            val state = VoiceoverRecordingState(
                status = RecordingStatus.RECORDING,
                outputFilePath = outFile.absolutePath,
                durationMs = 0L,
                errorMessage = null
            )
            _recordingState.value = state
            state
        } catch (e: Exception) {
            runCatching { outFile.delete() }
            currentOutputFile = null
            val errState = VoiceoverRecordingState(
                status = RecordingStatus.ERROR,
                outputFilePath = null,
                durationMs = 0L,
                errorMessage = e.message ?: "Unable to start voiceover recording"
            )
            _recordingState.value = errState
            errState
        }
    }

    fun pauseRecording(): VoiceoverRecordingState {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && _recordingState.value.status == RecordingStatus.RECORDING) {
            runCatching {
                recorder?.pause()
                accumulatedDurationMs += (System.currentTimeMillis() - startTimestampMs).coerceAtLeast(0L)
            }
            val paused = _recordingState.value.copy(
                status = RecordingStatus.PAUSED,
                durationMs = accumulatedDurationMs
            )
            _recordingState.value = paused
            return paused
        }
        return _recordingState.value
    }

    fun resumeRecording(): VoiceoverRecordingState {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && _recordingState.value.status == RecordingStatus.PAUSED) {
            runCatching {
                recorder?.resume()
                startTimestampMs = System.currentTimeMillis()
            }
            val resumed = _recordingState.value.copy(
                status = RecordingStatus.RECORDING
            )
            _recordingState.value = resumed
            return resumed
        }
        return _recordingState.value
    }

    fun stopRecording(): VoiceoverRecordingState {
        if (_recordingState.value.status == RecordingStatus.RECORDING) {
            accumulatedDurationMs += (System.currentTimeMillis() - startTimestampMs).coerceAtLeast(0L)
        }
        stopAndReleaseInternal(markCompleted = true)
        return _recordingState.value
    }

    fun cancelRecording() {
        stopAndReleaseInternal(markCompleted = false)
        runCatching { currentOutputFile?.delete() }
        currentOutputFile = null
        _recordingState.value = VoiceoverRecordingState(status = RecordingStatus.IDLE)
    }

    fun refreshDuration(): Long {
        if (_recordingState.value.status == RecordingStatus.RECORDING) {
            val total = accumulatedDurationMs + (System.currentTimeMillis() - startTimestampMs).coerceAtLeast(0L)
            _recordingState.value = _recordingState.value.copy(durationMs = total)
            return total
        }
        return _recordingState.value.durationMs
    }

    private fun stopAndReleaseInternal(markCompleted: Boolean) {
        val activeRecorder = recorder
        recorder = null
        if (activeRecorder != null) {
            runCatching { activeRecorder.stop() }
            runCatching { activeRecorder.reset() }
            runCatching { activeRecorder.release() }
        }

        if (markCompleted) {
            val filePath = currentOutputFile?.takeIf { it.exists() }?.absolutePath
            _recordingState.value = VoiceoverRecordingState(
                status = if (filePath != null) RecordingStatus.COMPLETED else RecordingStatus.ERROR,
                outputFilePath = filePath,
                durationMs = accumulatedDurationMs,
                errorMessage = if (filePath == null) "Recorded audio file not found" else null
            )
        }
    }

    fun release() {
        stopAndReleaseInternal(markCompleted = false)
    }
}
