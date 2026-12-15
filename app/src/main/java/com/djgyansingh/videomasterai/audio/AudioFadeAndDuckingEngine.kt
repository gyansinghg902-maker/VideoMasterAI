package com.djgyansingh.videomasterai.audio

import com.djgyansingh.videomasterai.model.AudioClip
import com.djgyansingh.videomasterai.model.AudioTrack
import kotlin.math.max
import kotlin.math.min

data class AudioEnvelopePoint(
    val positionMs: Long,
    val gain: Float,
    val isDuckingApplied: Boolean
)

class AudioFadeAndDuckingEngine {

    fun evaluateClipGain(
        clip: AudioClip,
        positionMs: Long,
        activeVoiceoverClips: List<AudioClip> = emptyList(),
        duckingRatio: Float = 0.30f,
        duckingRampMs: Long = 180L
    ): AudioEnvelopePoint {
        val pos = max(0L, positionMs)
        val clipEnd = clip.startTimeMs + clip.durationMs
        if (clip.isMuted || clip.durationMs <= 0L || pos < clip.startTimeMs || pos > clipEnd) {
            return AudioEnvelopePoint(
                positionMs = pos,
                gain = 0f,
                isDuckingApplied = false
            )
        }

        val localPos = (pos - clip.startTimeMs).coerceIn(0L, clip.durationMs)
        var gain = clip.volume.coerceIn(0f, 2f)

        // Fade-in envelope
        if (clip.fadeInMs > 0L && localPos < clip.fadeInMs) {
            val fadeInProgress = (localPos.toFloat() / clip.fadeInMs.toFloat()).coerceIn(0f, 1f)
            gain *= fadeInProgress
        }

        // Fade-out envelope
        val remainingMs = (clip.durationMs - localPos).coerceAtLeast(0L)
        if (clip.fadeOutMs > 0L && remainingMs < clip.fadeOutMs) {
            val fadeOutProgress = (remainingMs.toFloat() / clip.fadeOutMs.toFloat()).coerceIn(0f, 1f)
            gain *= fadeOutProgress
        }

        // Auto-ducking when voiceover is active and current clip is not itself a voiceover
        var duckingApplied = false
        if (!clip.isVoiceover && activeVoiceoverClips.isNotEmpty()) {
            val duckWeight = computeDuckingWeight(
                positionMs = pos,
                voiceovers = activeVoiceoverClips,
                rampMs = duckingRampMs.coerceAtLeast(1L)
            )
            if (duckWeight > 0f) {
                duckingApplied = true
                val clampedDuckTarget = duckingRatio.coerceIn(0.05f, 1.0f)
                val multiplier = 1.0f - (1.0f - clampedDuckTarget) * duckWeight
                gain *= multiplier
            }
        }

        return AudioEnvelopePoint(
            positionMs = pos,
            gain = min(2.0f, max(0f, gain)),
            isDuckingApplied = duckingApplied
        )
    }

    fun collectActiveVoiceovers(
        tracks: List<AudioTrack>,
        positionMs: Long
    ): List<AudioClip> {
        val pos = max(0L, positionMs)
        val result = mutableListOf<AudioClip>()
        for (track in tracks) {
            if (track.isMuted) continue
            for (clip in track.clips) {
                if (!clip.isMuted && clip.isVoiceover) {
                    val endMs = clip.startTimeMs + clip.durationMs
                    if (pos >= clip.startTimeMs && pos <= endMs) {
                        result.add(clip)
                    }
                }
            }
        }
        return result
    }

    private fun computeDuckingWeight(
        positionMs: Long,
        voiceovers: List<AudioClip>,
        rampMs: Long
    ): Float {
        var maxWeight = 0f
        for (vo in voiceovers) {
            val voEnd = vo.startTimeMs + vo.durationMs
            if (positionMs < vo.startTimeMs || positionMs > voEnd) continue

            val distFromStart = (positionMs - vo.startTimeMs).coerceAtLeast(0L)
            val distFromEnd = (voEnd - positionMs).coerceAtLeast(0L)
            val edgeDist = min(distFromStart, distFromEnd)
            val weight = if (edgeDist < rampMs) {
                (edgeDist.toFloat() / rampMs.toFloat()).coerceIn(0f, 1f)
            } else {
                1f
            }
            if (weight > maxWeight) {
                maxWeight = weight
            }
        }
        return maxWeight
    }
}
