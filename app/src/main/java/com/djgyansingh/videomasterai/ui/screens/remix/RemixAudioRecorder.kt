
package com.djgyansingh.videomasterai.ui.screens.remix

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.thread

class RemixAudioRecorder(
    private val outputFile: File,
    private val sampleRate: Int = 44100
) {

    private val isRecording = AtomicBoolean(false)
    private val lock = Any()

    @Volatile
    private var recorder: AudioRecord? = null

    @Volatile
    private var recordingThread: Thread? = null

    @Volatile
    private var failure: Throwable? = null

    private val bufferSize: Int

    init {
        require(sampleRate in 8000..48000) {
            "Unsupported sample rate"
        }

        val minimum = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        )

        require(minimum > 0) {
            "AudioRecord is not supported on this device"
        }

        bufferSize = maxOf(minimum * 2, 4096)
    }

    fun start() = synchronized(lock) {
        check(!isRecording.get()) {
            "Recording is already running"
        }

        check(recordingThread?.isAlive != true) {
            "Previous recording is still stopping"
        }

        failure = null
        outputFile.parentFile?.let {
            check(it.exists() || it.mkdirs()) {
                "Unable to create recording directory"
            }
        }

        val audioRecord = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            bufferSize
        )

        try {
            check(audioRecord.state == AudioRecord.STATE_INITIALIZED) {
                "Microphone initialization failed"
            }

            audioRecord.startRecording()

            check(
                audioRecord.recordingState ==
                    AudioRecord.RECORDSTATE_RECORDING
            ) {
                "Unable to start recording"
            }

            recorder = audioRecord
            isRecording.set(true)

            recordingThread = thread(
                name = "RemixAudioRecorder",
                start = true
            ) {
                recordLoop(audioRecord)
            }

        } catch (e: Exception) {
            isRecording.set(false)
            runCatching { audioRecord.release() }
            recorder = null
            throw e
        }
    }

    private fun recordLoop(audioRecord: AudioRecord) {
        var totalBytes = 0L

        try {
            FileOutputStream(outputFile, false).use { stream ->

                stream.write(ByteArray(44))

                val buffer = ByteArray(bufferSize)

                while (isRecording.get()) {
                    val read = audioRecord.read(
                        buffer,
                        0,
                        buffer.size
                    )

                    when {
                        read > 0 -> {
                            stream.write(buffer, 0, read)
                            totalBytes += read
                        }

                        read == 0 -> {
                            continue
                        }

                        read == AudioRecord.ERROR_INVALID_OPERATION ||
                        read == AudioRecord.ERROR_BAD_VALUE ||
                        read == AudioRecord.ERROR_DEAD_OBJECT -> {
                            throw IllegalStateException(
                                "AudioRecord error: $read"
                            )
                        }

                        else -> {
                            throw IllegalStateException(
                                "Audio recording failed: $read"
                            )
                        }
                    }
                }

                stream.flush()
                stream.fd.sync()
            }

            check(totalBytes > 0L) {
                "No audio was recorded"
            }

            writeWavHeader(totalBytes)

        } catch (e: Throwable) {
            failure = e
            runCatching { outputFile.delete() }

        } finally {
            isRecording.set(false)

            runCatching {
                if (
                    audioRecord.recordingState ==
                    AudioRecord.RECORDSTATE_RECORDING
                ) {
                    audioRecord.stop()
                }
            }

            runCatching {
                audioRecord.release()
            }

            synchronized(lock) {
                if (recorder === audioRecord) {
                    recorder = null
                }
            }
        }
    }

    private fun writeWavHeader(dataSize: Long) {
        require(dataSize <= Int.MAX_VALUE - 36L) {
            "Recording is too large for standard WAV format"
        }

        RandomAccessFile(outputFile, "rw").use { file ->

            val byteRate = sampleRate * 2

            file.seek(0)

            file.writeBytes("RIFF")
            writeIntLE(file, (36L + dataSize).toInt())

            file.writeBytes("WAVE")
            file.writeBytes("fmt ")

            writeIntLE(file, 16)
            writeShortLE(file, 1)
            writeShortLE(file, 1)

            writeIntLE(file, sampleRate)
            writeIntLE(file, byteRate)

            writeShortLE(file, 2)
            writeShortLE(file, 16)

            file.writeBytes("data")
            writeIntLE(file, dataSize.toInt())
        }
    }

    fun stop(): File {
        val activeRecorder: AudioRecord?
        val activeThread: Thread?

        synchronized(lock) {
            isRecording.set(false)
            activeRecorder = recorder
            activeThread = recordingThread

            runCatching {
                activeRecorder?.stop()
            }
        }

        if (activeThread != null &&
            activeThread !== Thread.currentThread()
        ) {
            activeThread.join(10000)
        }

        check(activeThread?.isAlive != true) {
            "Recording thread did not stop"
        }

        failure?.let {
            throw IllegalStateException(
                "Recording failed",
                it
            )
        }

        check(
            outputFile.exists() &&
                outputFile.length() > 44
        ) {
            "Recording file is empty"
        }

        return outputFile
    }

    fun isRecording(): Boolean = isRecording.get()

    fun release() {
        if (isRecording.get()) {
            runCatching { stop() }
        }

        synchronized(lock) {
            recorder?.let {
                runCatching { it.release() }
            }

            recorder = null
        }
    }

    private fun writeIntLE(
        file: RandomAccessFile,
        value: Int
    ) {
        file.write(value and 0xFF)
        file.write((value shr 8) and 0xFF)
        file.write((value shr 16) and 0xFF)
        file.write((value shr 24) and 0xFF)
    }

    private fun writeShortLE(
        file: RandomAccessFile,
        value: Int
    ) {
        file.write(value and 0xFF)
        file.write((value shr 8) and 0xFF)
    }
}
