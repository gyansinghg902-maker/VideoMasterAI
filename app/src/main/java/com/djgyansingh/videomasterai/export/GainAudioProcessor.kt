
package com.djgyansingh.videomasterai.export

import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

class GainAudioProcessor(
    initialVolume: Float = 1f
) : BaseAudioProcessor() {

    @Volatile
    private var volume: Float = initialVolume.coerceIn(0f, 1f)

    fun setVolume(value: Float) {
        volume = value.coerceIn(0f, 1f)
    }

    fun setMuted(muted: Boolean) {
        volume = if (muted) 0f else 1f
    }

    override fun onConfigure(
        inputAudioFormat: AudioProcessor.AudioFormat
    ): AudioProcessor.AudioFormat {
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val output = replaceOutputBuffer(inputBuffer.remaining())
        val gain = volume

        inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
        output.order(ByteOrder.LITTLE_ENDIAN)

        while (inputBuffer.remaining() >= 2) {
            val sample = inputBuffer.short.toInt()
            val adjusted = (sample * gain)
                .roundToInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

            output.putShort(adjusted.toShort())
        }

        output.flip()
    }
}
