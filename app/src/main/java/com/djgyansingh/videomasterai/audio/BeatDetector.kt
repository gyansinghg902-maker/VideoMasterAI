
package com.djgyansingh.videomasterai.audio

import com.djgyansingh.videomasterai.model.BeatMarker
import com.djgyansingh.videomasterai.model.TimelineState
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class BeatDetectionConfig(
    val sampleRateHz: Int = 44_100,
    val channelCount: Int = 1,
    val windowDurationMs: Long = 50L,
    val sensitivity: Float = 1.35f,
    val minBeatIntervalMs: Long = 240L,
    val fallbackBpm: Int = 120
)

data class BeatAnalysisResult(
    val beatTimestampsMs: List<Long>,
    val estimatedBpm: Int,
    val energyEnvelope: List<Float>
)

class BeatDetector {

    fun detectBeatsFromPcm16(
        pcmSamples: ShortArray,
        config: BeatDetectionConfig = BeatDetectionConfig()
    ): BeatAnalysisResult {
        val safeSampleRate = max(8_000, config.sampleRateHz)
        val safeChannels = max(1, config.channelCount)
        val totalFrames = pcmSamples.size / safeChannels

        if (totalFrames <= 0) {
            return BeatAnalysisResult(
                emptyList(),
                config.fallbackBpm,
                emptyList()
            )
        }

        val samplesPerWindow = max(
            1,
            ((safeSampleRate * config.windowDurationMs) / 1_000L).toInt()
        )
        val frameStride = max(1, samplesPerWindow * safeChannels)
        val energies = ArrayList<Float>()

        var index = 0
        while (index + frameStride <= pcmSamples.size) {
            var sumSquares = 0.0
            var count = 0
            val end = index + frameStride
            var i = index

            while (i < end) {
                val normalized =
                    pcmSamples[i].toDouble() / Short.MAX_VALUE.toDouble()
                sumSquares += normalized * normalized
                count++
                i++
            }

            val rms = if (count > 0) {
                kotlin.math.sqrt(sumSquares / count).toFloat()
            } else {
                0f
            }

            energies.add(rms)
            index += frameStride
        }

        if (energies.isEmpty()) {
            return BeatAnalysisResult(
                emptyList(),
                config.fallbackBpm,
                emptyList()
            )
        }

        val maxEnergy = energies.maxOrNull() ?: 0f

        if (maxEnergy <= 0.002f) {
            val totalDurationMs =
                ((totalFrames.toDouble() / safeSampleRate) * 1_000.0).toLong()

            val fallbackBeats = generateTempoGridBeats(
                durationMs = totalDurationMs,
                bpm = config.fallbackBpm
            )

            return BeatAnalysisResult(
                beatTimestampsMs = fallbackBeats,
                estimatedBpm = config.fallbackBpm,
                energyEnvelope = energies.map {
                    it / max(maxEnergy, 0.0001f)
                }
            )
        }

        val normalizedEnergies =
            energies.map { (it / maxEnergy).coerceIn(0f, 1f) }

        val localHistorySize = 8
        val minInterval = config.minBeatIntervalMs.coerceAtLeast(100L)
        val beats = mutableListOf<Long>()

        for (i in normalizedEnergies.indices) {
            val startIdx = max(0, i - localHistorySize)
            val endIdx = min(normalizedEnergies.lastIndex, i + localHistorySize)

            var localAvg = 0f
            var windowCount = 0

            for (j in startIdx..endIdx) {
                localAvg += normalizedEnergies[j]
                windowCount++
            }

            localAvg = if (windowCount > 0) {
                localAvg / windowCount
            } else {
                0f
            }

            val currentEnergy = normalizedEnergies[i]

            val isLocalPeak =
                (i == 0 || currentEnergy >= normalizedEnergies[i - 1]) &&
                (i == normalizedEnergies.lastIndex ||
                    currentEnergy >= normalizedEnergies[i + 1])

            val threshold = max(0.18f, localAvg * config.sensitivity)

            if (isLocalPeak && currentEnergy >= threshold) {
                val timestampMs =
                    (i.toLong() * samplesPerWindow * 1_000L) /
                        safeSampleRate.toLong()

                val lastBeat = beats.lastOrNull()

                if (lastBeat == null ||
                    timestampMs - lastBeat >= minInterval
                ) {
                    beats.add(timestampMs)
                }
            }
        }

        return BeatAnalysisResult(
            beatTimestampsMs = beats,
            estimatedBpm = estimateBpmFromBeats(
                beats,
                config.fallbackBpm
            ),
            energyEnvelope = normalizedEnergies
        )
    }

    fun generateTempoGridBeats(
        durationMs: Long,
        bpm: Int = 120,
        offsetMs: Long = 0L
    ): List<Long> {
        val safeDuration = max(0L, durationMs)
        val safeBpm = bpm.coerceIn(50, 240)

        if (safeDuration <= 0L) return emptyList()

        val intervalMs = max(150L, 60_000L / safeBpm)
        val result = mutableListOf<Long>()
        var current = max(0L, offsetMs)

        while (current <= safeDuration) {
            result.add(current)
            current += intervalMs
        }

        return result
    }

    fun estimateBpmFromBeats(
        beatTimestampsMs: List<Long>,
        fallbackBpm: Int = 120
    ): Int {
        if (beatTimestampsMs.size < 2) {
            return fallbackBpm.coerceIn(50, 240)
        }

        val intervals = mutableListOf<Long>()

        for (i in 1 until beatTimestampsMs.size) {
            val diff = beatTimestampsMs[i] - beatTimestampsMs[i - 1]

            if (diff in 220L..2_000L) {
                intervals.add(diff)
            }
        }

        if (intervals.isEmpty()) {
            return fallbackBpm.coerceIn(50, 240)
        }

        val avgIntervalMs = intervals.average()

        if (avgIntervalMs <= 0.0) {
            return fallbackBpm.coerceIn(50, 240)
        }

        var rawBpm = 60_000.0 / avgIntervalMs

        while (rawBpm < 70.0) rawBpm *= 2.0
        while (rawBpm > 180.0) rawBpm /= 2.0

        return rawBpm.toInt().coerceIn(60, 185)
    }

    fun applyBeatsToTimeline(
        timelineState: TimelineState,
        beatTimestampsMs: List<Long>,
        replaceExisting: Boolean = true
    ): TimelineState {
        val merged = if (replaceExisting) {
            beatTimestampsMs.distinct().sorted()
        } else {
            (
                timelineState.beatMarkers.map { it.timeMs } +
                    beatTimestampsMs
                ).distinct().sorted()
        }

        val markers = merged.map { timestamp ->
            BeatMarker(
                timeMs = timestamp,
                label = "Beat",
                isManual = false
            )
        }

        return timelineState.copy(
            beatMarkers = markers
        )
    }

    fun nearestBeatMs(
        playheadMs: Long,
        beatTimestampsMs: List<Long>,
        snapThresholdMs: Long = 120L
    ): Long? {
        if (beatTimestampsMs.isEmpty()) return null

        val closest = beatTimestampsMs.minByOrNull {
            abs(it - playheadMs)
        } ?: return null

        return if (abs(closest - playheadMs) <= snapThresholdMs) {
            closest
        } else {
            null
        }
    }
}
