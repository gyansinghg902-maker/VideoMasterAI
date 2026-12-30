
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

    @Volatile
    private var recorder: AudioRecord? = null

    @Volatile
    private var recordingThread: Thread? = null

    @Volatile
    private var failure: Throwable? = null

    private val bufferSize: Int =
        AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).let {
            require(it > 0) {
                "AudioRecord is not supported on this device"
            }
            maxOf(it * 2, 4096)
        }

    fun start() {
        check(isRecording.compareAndSet(false, true)) {
            "Recording is already running"
        }

        failure = null

        try {
            outputFile.parentFile?.mkdirs()

            val audioRecord = AudioRecord(
                MediaRecorder.AudioSource.MIC,
                sampleRate,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                bufferSize
            )

            check(
                audioRecord.state == AudioRecord.STATE_INITIALIZED
            ) {
                "Microphone initialization failed"
            }

            recorder = audioRecord
            audioRecord.startRecording()

            check(
                audioRecord.recordingState ==
                    AudioRecord.RECORDSTATE_RECORDING
            ) {
                "Unable to start recording"
            }

            recordingThread = thread(
                name = "RemixAudioRecorder",
                start = true
            ) {
                recordLoop(audioRecord)
            }

        } catch (e: Exception) {
            isRecording.set(false)
            recorder?.release()
            recorder = null
            throw e
        }
    }

    private fun recordLoop(audioRecord: AudioRecord) {
        var totalBytes = 0L

        try {
            FileOutputStream(outputFile).use { stream ->

                stream.write(ByteArray(44))

                val buffer = ByteArray(bufferSize)

                while (isRecording.get()) {

                    val read = audioRecord.read(
                        buffer,
                        0,
                        buffer.size
                    )

                    if (read > 0) {
                        stream.write(buffer, 0, read)
                        totalBytes += read
                    } else if (
                        read != AudioRecord.ERROR_INVALID_OPERATION &&
                        read != AudioRecord.ERROR_BAD_VALUE
                    ) {
                        throw IllegalStateException(
                            "Audio recording failed: $read"
                        )
                    }
                }

                stream.flush()
            }

            if (totalBytes > 0L) {
                writeWavHeader(totalBytes)
            } else {
                outputFile.delete()
                throw IllegalStateException(
                    "No audio was recorded"
                )
            }

        } catch (e: Throwable) {
            failure = e
            outputFile.delete()
        } finally {
            isRecording.set(false)
            runCatching {
                audioRecord.stop()
            }
            runCatching {
                audioRecord.release()
            }

            if (recorder === audioRecord) {
                recorder = null
            }
        }
    }

    private fun writeWavHeader(dataSize: Long) {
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
        if (isRecording.compareAndSet(true, false)) {
            runCatching {
                recorder?.stop()
            }
        }

        recordingThread?.join(5000)

        check(recordingThread?.isAlive != true) {
            "Recording thread did not stop"
        }

        failure?.let {
            throw IllegalStateException(
                "Recording failed",
                it
            )
        }

        check(outputFile.exists() && outputFile.length() > 44) {
            "Recording file is empty"
        }

        return outputFile
    }

    fun isRecording(): Boolean = isRecording.get()

    fun release() {
        if (isRecording.get()) {
            runCatching { stop() }
        }

        recorder?.let {
            runCatching { it.release() }
        }

        recorder = null
        recordingThread = null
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
