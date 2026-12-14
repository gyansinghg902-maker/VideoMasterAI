@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.media

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

class GainAudioProcessor(
    volume: Float = 1f
) : BaseAudioProcessor() {

    private var gain: Float = volume.coerceIn(0f, 2f)

    fun setVolume(volume: Float) {
        gain = volume.coerceIn(0f, 2f)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            inputAudioFormat
        } else {
            AudioFormat.NOT_SET
        }
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        val outputBuffer = replaceOutputBuffer(remaining)

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        val currentGain = gain

        while (inputBuffer.remaining() >= 2) {
            val sample = inputBuffer.short.toInt()

            val adjusted = (sample * currentGain)
                .toInt()
                .coerceIn(
                    Short.MIN_VALUE.toInt(),
                    Short.MAX_VALUE.toInt()
                )

            outputBuffer.putShort(adjusted.toShort())
        }

        outputBuffer.flip()
    }
}
