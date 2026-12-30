
package com.djgyansingh.videomasterai.ui.screens.remix

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class RemixBeatAnalysis(
    val bpm: Float,
    val confidence: Float,
    val beatPositionsMs: List<Long>,
    val energy: Float
)

class RemixAudioAnalyzer(
    private val sampleRate: Int = 44100,
    private val hopSize: Int = 512
) {

    init {
        require(sampleRate > 0)
        require(hopSize > 0)
    }

    fun analyze(samples: FloatArray): RemixBeatAnalysis {
        if (samples.size < sampleRate) {
            return RemixBeatAnalysis(
                bpm = 0f,
                confidence = 0f,
                beatPositionsMs = emptyList(),
                energy = 0f
            )
        }

        val frameCount = samples.size / hopSize
        val energy = FloatArray(frameCount)

        for (frame in 0 until frameCount) {
            val start = frame * hopSize
            val end = minOf(start + hopSize, samples.size)

            var sum = 0.0

            for (i in start until end) {
                val value = samples[i].toDouble()
                sum += value * value
            }

            energy[frame] =
                sqrt(sum / max(1, end - start)).toFloat()
        }

        val onset = FloatArray(frameCount)

        for (i in 1 until frameCount) {
            onset[i] = max(
                0f,
                energy[i] - energy[i - 1]
            )
        }

        val minLag = (60f * sampleRate /
            (240f * hopSize)).toInt().coerceAtLeast(1)

        val maxLag = (60f * sampleRate /
            (40f * hopSize)).toInt().coerceAtMost(frameCount / 2)

        var bestLag = 0
        var bestScore = 0.0
        var secondScore = 0.0

        for (lag in minLag..maxLag) {
            var score = 0.0

            for (i in lag until frameCount) {
                score += onset[i].toDouble() *
                    onset[i - lag].toDouble()
            }

            if (score > bestScore) {
                secondScore = bestScore
                bestScore = score
                bestLag = lag
            } else if (score > secondScore) {
                secondScore = score
            }
        }

        if (bestLag <= 0 || bestScore <= 0.0) {
            return RemixBeatAnalysis(
                bpm = 0f,
                confidence = 0f,
                beatPositionsMs = emptyList(),
                energy = energy.average().toFloat()
            )
        }

        val framesPerSecond =
            sampleRate.toFloat() / hopSize

        val bpm = 60f * framesPerSecond / bestLag

        val confidence = (
            bestScore / (bestScore + secondScore + 1e-9)
            ).toFloat().coerceIn(0f, 1f)

        val beatIntervalMs =
            60000f / bpm

        val beatPositions = mutableListOf<Long>()

        var position = 0f

        while (position < samples.size * 1000f / sampleRate) {
            beatPositions.add(position.toLong())
            position += beatIntervalMs
        }

        return RemixBeatAnalysis(
            bpm = bpm,
            confidence = confidence,
            beatPositionsMs = beatPositions,
            energy = energy.average().toFloat()
        )
    }
}
