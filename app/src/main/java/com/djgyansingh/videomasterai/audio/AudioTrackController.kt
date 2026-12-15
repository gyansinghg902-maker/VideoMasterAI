package com.djgyansingh.videomasterai.audio

import com.djgyansingh.videomasterai.model.AudioClip
import com.djgyansingh.videomasterai.model.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.math.max

class AudioTrackController(
    initialTracks: List<AudioTrack> = emptyList()
) {

    private val _tracks = MutableStateFlow(initialTracks)
    val tracks: StateFlow<List<AudioTrack>> = _tracks.asStateFlow()

    fun setTracks(newTracks: List<AudioTrack>) {
        _tracks.value = newTracks
    }

    fun addTrack(
        name: String = "Audio Track",
        isVoiceoverTrack: Boolean = false
    ): AudioTrack {
        val created = AudioTrack(
            id = UUID.randomUUID().toString(),
            name = name,
            isMuted = false,
            isSolo = false,
            volume = 1.0f,
            clips = emptyList()
        ).let { track ->
            if (isVoiceoverTrack && track.name == "Audio Track") {
                track.copy(name = "Voiceover")
            } else {
                track
            }
        }
        _tracks.value = _tracks.value + created
        return created
    }

    fun removeTrack(trackId: String): Boolean {
        val current = _tracks.value
        val updated = current.filterNot { it.id == trackId }
        if (updated.size == current.size) return false
        _tracks.value = updated
        return true
    }

    fun toggleMuteTrack(trackId: String) {
        _tracks.value = _tracks.value.map { track ->
            if (track.id == trackId) track.copy(isMuted = !track.isMuted) else track
        }
    }

    fun setTrackVolume(trackId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 2f)
        _tracks.value = _tracks.value.map { track ->
            if (track.id == trackId) track.copy(volume = clamped) else track
        }
    }

    fun addClipToTrack(
        trackId: String,
        mediaUri: String,
        label: String,
        startTimeMs: Long,
        durationMs: Long,
        isVoiceover: Boolean = false,
        fadeInMs: Long = 0L,
        fadeOutMs: Long = 0L
    ): AudioClip? {
        if (durationMs <= 0L) return null
        val newClip = AudioClip(
            id = UUID.randomUUID().toString(),
            mediaUri = mediaUri,
            label = label,
            startTimeMs = max(0L, startTimeMs),
            durationMs = durationMs,
            trimStartMs = 0L,
            trimEndMs = durationMs,
            volume = 1.0f,
            fadeInMs = max(0L, fadeInMs),
            fadeOutMs = max(0L, fadeOutMs),
            isMuted = false,
            isVoiceover = isVoiceover
        )

        var added = false
        _tracks.value = _tracks.value.map { track ->
            if (track.id == trackId) {
                added = true
                track.copy(clips = track.clips + newClip)
            } else {
                track
            }
        }
        return if (added) newClip else null
    }

    fun removeClip(clipId: String): Boolean {
        var removed = false
        _tracks.value = _tracks.value.map { track ->
            val filtered = track.clips.filterNot { clip ->
                if (clip.id == clipId) {
                    removed = true
                    true
                } else {
                    false
                }
            }
            track.copy(clips = filtered)
        }
        return removed
    }

    fun updateClipTiming(
        clipId: String,
        startTimeMs: Long,
        durationMs: Long
    ) {
        val safeStart = max(0L, startTimeMs)
        val safeDuration = max(50L, durationMs)
        _tracks.value = _tracks.value.map { track ->
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) {
                        clip.copy(
                            startTimeMs = safeStart,
                            durationMs = safeDuration,
                            trimEndMs = clip.trimStartMs + safeDuration
                        )
                    } else {
                        clip
                    }
                }
            )
        }
    }

    fun updateClipFades(
        clipId: String,
        fadeInMs: Long,
        fadeOutMs: Long
    ) {
        _tracks.value = _tracks.value.map { track ->
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) {
                        clip.copy(
                            fadeInMs = max(0L, fadeInMs),
                            fadeOutMs = max(0L, fadeOutMs)
                        )
                    } else {
                        clip
                    }
                }
            )
        }
    }

    fun updateClipVolume(clipId: String, volume: Float) {
        val clamped = volume.coerceIn(0f, 2f)
        _tracks.value = _tracks.value.map { track ->
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) clip.copy(volume = clamped) else clip
                }
            )
        }
    }

    fun toggleMuteClip(clipId: String) {
        _tracks.value = _tracks.value.map { track ->
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id == clipId) clip.copy(isMuted = !clip.isMuted) else clip
                }
            )
        }
    }
}
