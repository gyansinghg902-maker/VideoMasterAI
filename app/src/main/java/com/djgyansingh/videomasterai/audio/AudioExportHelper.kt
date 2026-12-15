package com.djgyansingh.videomasterai.audio

import com.djgyansingh.videomasterai.model.AudioClip
import com.djgyansingh.videomasterai.model.AudioTrack
import kotlin.math.max
import kotlin.math.min

data class AudioExportSegment(
    val sourceUri: String,
    val startTimeMs: Long,
    val durationMs: Long,
    val trimStartMs: Long,
    val trimEndMs: Long,
    val volume: Float,
    val fadeInMs: Long,
    val fadeOutMs: Long,
    val isVoiceover: Boolean
)

data class AudioExportPlan(
    val totalDurationMs: Long,
    val sampleRateHz: Int,
    val bitRateBps: Int,
    val segments: List<AudioExportSegment>
)

class AudioExportHelper(
    private val fadeAndDuckingEngine: AudioFadeAndDuckingEngine = AudioFadeAndDuckingEngine()
) {

    fun buildExportPlan(
        tracks: List<AudioTrack>,
        timelineDurationMs: Long,
        sampleRateHz: Int = 48_000,
        bitRateBps: Int = 192_000
    ): AudioExportPlan {
        val safeTotalDuration = max(0L, timelineDurationMs)
        val safeSampleRate = sampleRateHz.coerceIn(16_000, 96_000)
        val safeBitRate = bitRateBps.coerceIn(64_000, 512_000)

        val segments = mutableListOf<AudioExportSegment>()

        for (track in tracks) {
            if (track.isMuted) continue
            val trackVolume = track.volume.coerceIn(0f, 2f)

            for (clip in track.clips) {
                if (clip.isMuted || clip.durationMs <= 0L || clip.mediaUri.isBlank()) continue
                if (clip.startTimeMs >= safeTotalDuration && safeTotalDuration > 0L) continue

                val clippedDuration = if (safeTotalDuration > 0L) {
                    min(clip.durationMs, (safeTotalDuration - clip.startTimeMs).coerceAtLeast(0L))
                } else {
                    clip.durationMs
                }
                if (clippedDuration <= 0L) continue

                val effectiveVolume = min(2.0f, clip.volume.coerceIn(0f, 2f) * trackVolume)
                val safeTrimStart = max(0L, clip.trimStartMs)
                val safeTrimEnd = if (clip.trimEndMs > safeTrimStart) {
                    min(clip.trimEndMs, safeTrimStart + clippedDuration)
                } else {
                    safeTrimStart + clippedDuration
                }

                segments.add(
                    AudioExportSegment(
                        sourceUri = clip.mediaUri,
                        startTimeMs = max(0L, clip.startTimeMs),
                        durationMs = clippedDuration,
                        trimStartMs = safeTrimStart,
                        trimEndMs = safeTrimEnd,
                        volume = effectiveVolume,
                        fadeInMs = max(0L, clip.fadeInMs),
                        fadeOutMs = max(0L, clip.fadeOutMs),
                        isVoiceover = clip.isVoiceover
                    )
                )
            }
        }

        segments.sortBy { it.startTimeMs }

        return AudioExportPlan(
            totalDurationMs = safeTotalDuration,
            sampleRateHz = safeSampleRate,
            bitRateBps = safeBitRate,
            segments = segments
        )
    }

    fun evaluateGainEnvelope(
        tracks: List<AudioTrack>,
        positionMs: Long,
        stepMs: Long = 50L
    ): List<AudioEnvelopePoint> {
        val safeStep = stepMs.coerceAtLeast(10L)
        val maxEndMs = tracks.flatMap { t ->
            if (t.isMuted) emptyList() else t.clips.map { it.startTimeMs + it.durationMs }
        }.maxOrNull() ?: 0L

        if (maxEndMs <= 0L) return emptyList()

        val points = mutableListOf<AudioEnvelopePoint>()
        var cursor = 0L
        while (cursor <= maxEndMs) {
            val activeVoiceovers = fadeAndDuckingEngine.collectActiveVoiceovers(tracks, cursor)
            var combinedGain = 0f
            var anyDucked = false

            for (track in tracks) {
                if (track.isMuted) continue
                for (clip in track.clips) {
                    val point = fadeAndDuckingEngine.evaluateClipGain(
                        clip = clip,
                        positionMs = cursor,
                        activeVoiceoverClips = activeVoiceovers
                    )
                    if (point.gain > 0f) {
                        combinedGain += point.gain * track.volume.coerceIn(0f, 2f)
                        if (point.isDuckingApplied) {
                            anyDucked = true
                        }
                    }
                }
            }

            points.add(
                AudioEnvelopePoint(
                    positionMs = cursor,
                    gain = min(2.0f, combinedGain),
                    isDuckingApplied = anyDucked
                )
            )
            cursor += safeStep
        }

        return points
    }
}
