
package com.djgyansingh.videomasterai.media

import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.C
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * PCM audio volume processor for Media3 Transformer.
 * volume = 0.0f means mute, 1.0f means original volume.
 */
class GainAudioProcessor(
    private var volume: Float = 1.0f
) : BaseAudioProcessor() {

    fun setVolume(value: Float) {
        volume = value.coerceIn(0.0f, 2.0f)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            return AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val outputBuffer = replaceOutputBuffer(inputBuffer.remaining())
        val gain = volume.coerceIn(0.0f, 2.0f)

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        outputBuffer.order(ByteOrder.LITTLE_ENDIAN)

        while (inputBuffer.remaining() >= 2) {
            val sample = inputBuffer.short.toInt()
            val adjusted = (sample * gain).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

            outputBuffer.putShort(adjusted.toShort())
        }

        outputBuffer.flip()
    }
}
