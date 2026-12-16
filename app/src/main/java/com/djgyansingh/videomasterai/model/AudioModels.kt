
package com.djgyansingh.videomasterai.model

import java.util.UUID

enum class AudioTrackKind {
    BACKGROUND_MUSIC,
    VOICEOVER,
    SOUND_EFFECT,
    ORIGINAL_CLIP_AUDIO
}

data class SoundEffectItem(
    val id: String,
    val title: String,
    val category: String,
    val assetUri: String,
    val durationMs: Long
)

data class AudioClipConfig(
    val id: String = UUID.randomUUID().toString(),
    val kind: AudioTrackKind,
    val title: String,
    val uri: String,
    val startTimeMs: Long,
    val durationMs: Long,
    val gain: Float = 1f,
    val isMuted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val tempoMultiplier: Float = 1f,
    val snapToBeats: Boolean = false
)

data class AudioMixConfig(
    val masterVolume: Float = 1f,
    val duckingEnabled: Boolean = true,
    val duckingLevel: Float = 0.25f,
    val clips: List<AudioClipConfig> = emptyList()
)

// Compatibility models used by audio engine and editor.
data class AudioClip(
    val id: String = UUID.randomUUID().toString(),
    val mediaUri: String,
    val label: String,
    val startTimeMs: Long,
    val durationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = durationMs,
    val volume: Float = 1f,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isMuted: Boolean = false,
    val isVoiceover: Boolean = false
)

data class AudioTrack(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val volume: Float = 1f,
    val clips: List<AudioClip> = emptyList()
)
