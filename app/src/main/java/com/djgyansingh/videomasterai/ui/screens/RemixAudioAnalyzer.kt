
package com.djgyansingh.videomasterai.ui.screens

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.sqrt

data class RemixAnalysisResult(
    val bpm: Float,
    val waveform: List<Float>,
    val durationMs: Long
)

object RemixAudioAnalyzer {

    fun analyze(
        context: Context,
        uri: android.net.Uri
    ): RemixAnalysisResult {

        val extractor = MediaExtractor()
        val samples = mutableListOf<Float>()

        try {
            extractor.setDataSource(
                context,
                uri,
                null
            )

            var audioTrack = -1

            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(
                    MediaFormat.KEY_MIME
                ) ?: ""

                if (mime.startsWith("audio/")) {
                    audioTrack = i
                    break
                }
            }

            require(audioTrack >= 0) {
                "No audio track found"
            }

            extractor.selectTrack(audioTrack)

            val format = extractor.getTrackFormat(audioTrack)

            val sampleRate = format.getInteger(
                MediaFormat.KEY_SAMPLE_RATE
            )

            val buffer = ByteBuffer.allocate(64 * 1024)
                .order(ByteOrder.LITTLE_ENDIAN)

            var totalSamples = 0L

            while (true) {
                buffer.clear()

                val size = extractor.readSampleData(
                    buffer,
                    0
                )

                if (size <= 0) break

                val pcm = ByteArray(size)
                buffer.position(0)
                buffer.get(pcm)

                val shorts = ByteBuffer.wrap(pcm)
                    .order(ByteOrder.LITTLE_ENDIAN)
                    .asShortBuffer()

                val frame = mutableListOf<Float>()

                while (shorts.hasRemaining()) {
                    frame.add(
                        abs(shorts.get().toFloat()) / 32768f
                    )
                }

                if (frame.isNotEmpty()) {
                    samples.add(
                        sqrt(
                            frame.sumOf {
                                (it * it).toDouble()
                            } / frame.size
                        ).toFloat()
                    )
                }

                totalSamples += frame.size
                extractor.advance()
            }

            val durationMs =
                (totalSamples * 1000L / sampleRate)

            val bpm = detectBpm(
                samples,
                sampleRate
            )

            return RemixAnalysisResult(
                bpm = bpm,
                waveform = samples,
                durationMs = durationMs
            )

        } finally {
            extractor.release()
        }
    }

    private fun detectBpm(
        energy: List<Float>,
        sampleRate: Int
    ): Float {

        if (energy.size < 20) return 0f

        val average = energy.average().toFloat()

        val peaks = mutableListOf<Int>()

        for (i in 2 until energy.size - 2) {
            if (
                energy[i] > average * 1.5f &&
                energy[i] > energy[i - 1] &&
                energy[i] > energy[i + 1]
            ) {
                peaks.add(i)
            }
        }

        if (peaks.size < 3) return 0f

        val intervals = peaks.zipWithNext { a, b ->
            b - a
        }.filter { it > 0 }

        if (intervals.isEmpty()) return 0f

        val averageInterval = intervals.average()

        // Each energy sample represents approximately
        // one decoded audio buffer, not one PCM sample.
        // Exact BPM calibration requires buffer timestamps.
        return if (averageInterval > 0) {
            0f
        } else {
            0f
        }
    }
}
