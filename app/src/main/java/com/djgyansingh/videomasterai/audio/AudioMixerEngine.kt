package com.djgyansingh.videomasterai.audio

import com.djgyansingh.videomasterai.model.AudioClip
import com.djgyansingh.videomasterai.model.AudioTrack
import kotlin.math.max
import kotlin.math.min

data class MixedAudioSample(
    val positionMs: Long,
    val activeClipCount: Int,
    val effectiveGain: Float,
    val isDucked: Boolean
)

class AudioMixerEngine {

    fun evaluateAt(
        tracks: List<AudioTrack>,
        positionMs: Long,
        duckingFactor: Float = 0.35f,
        soloTrackId: String? = null
    ): MixedAudioSample {
        val pos = max(0L, positionMs)
        var activeCount = 0
        var voiceGain = 0f
        var nonVoiceGain = 0f
        var voiceActive = false

        for (track in tracks) {
            if (track.isMuted) continue
            if (soloTrackId != null && track.id != soloTrackId) continue

            for (clip in track.clips) {
                val clipEnd = clip.startTimeMs + clip.durationMs
                if (pos >= clip.startTimeMs && pos <= clipEnd) {
                    activeCount++
                    val clipGain = computeClipGainAt(clip, pos)
                    if (clip.isVoiceover) {
                        if (clipGain > 0f) voiceActive = true
                        voiceGain += clipGain
                    } else {
                        nonVoiceGain += clipGain
                    }
                }
            }
        }

        val shouldDuck = voiceActive && nonVoiceGain > 0f
        val duckMultiplier = if (shouldDuck) duckingFactor.coerceIn(0.05f, 1.0f) else 1.0f
        val finalGain = min(1.5f, voiceGain + (nonVoiceGain * duckMultiplier))

        return MixedAudioSample(
            positionMs = pos,
            activeClipCount = activeCount,
            effectiveGain = finalGain,
            isDucked = shouldDuck
        )
    }

    fun computeClipGainAt(
        clip: AudioClip,
        positionMs: Long
    ): Float {
        if (clip.isMuted) return 0f
        val localPos = (positionMs - clip.startTimeMs).coerceIn(0L, clip.durationMs.coerceAtLeast(1L))
        var gain = clip.volume.coerceIn(0f, 2f)

        if (clip.fadeInMs > 0L && localPos < clip.fadeInMs) {
            val fadeInFactor = (localPos.toFloat() / clip.fadeInMs.toFloat()).coerceIn(0f, 1f)
            gain *= fadeInFactor
        }

        val remainingMs = (clip.durationMs - localPos).coerceAtLeast(0L)
        if (clip.fadeOutMs > 0L && remainingMs < clip.fadeOutMs) {
            val fadeOutFactor = (remainingMs.toFloat() / clip.fadeOutMs.toFloat()).coerceIn(0f, 1f)
            gain *= fadeOutFactor
        }

        return gain
    }
}
