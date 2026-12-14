package com.djgyansingh.videomasterai.engine

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import java.io.File
import java.util.UUID

data class TimelineClip(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val startMs: Long,
    val endMs: Long,
    val speed: Float = 1.0f,
    val volume: Float = 1.0f,
    val isMuted: Boolean = false,
    val isReversed: Boolean = false
) {
    val durationMs: Long
        get() = ((endMs - startMs).coerceAtLeast(0L) / speed.coerceAtLeast(0.1f)).toLong()
}

class VideoEditorEngine(private val context: Context) {

    // 1. SPLIT CLIP
    fun splitClipAt(
        clips: List<TimelineClip>,
        playheadMs: Long
    ): List<TimelineClip> {
        var accumulatedTime = 0L
        val updatedClips = mutableListOf<TimelineClip>()

        for (clip in clips) {
            val clipEndOnTimeline = accumulatedTime + clip.durationMs

            if (
                playheadMs > accumulatedTime + 200L &&
                playheadMs < clipEndOnTimeline - 200L
            ) {
                val offsetInClipMs =
                    ((playheadMs - accumulatedTime) * clip.speed).toLong()

                val splitPointOriginalMs = clip.startMs + offsetInClipMs

                val firstHalf = clip.copy(
                    id = UUID.randomUUID().toString(),
                    endMs = splitPointOriginalMs
                )

                val secondHalf = clip.copy(
                    id = UUID.randomUUID().toString(),
                    startMs = splitPointOriginalMs
                )

                updatedClips.add(firstHalf)
                updatedClips.add(secondHalf)
            } else {
                updatedClips.add(clip)
            }

            accumulatedTime = clipEndOnTimeline
        }

        return updatedClips
    }

    // 2. DUPLICATE SELECTED CLIP
    fun duplicateClip(
        clips: List<TimelineClip>,
        clipId: String
    ): Pair<List<TimelineClip>, String?> {
        val index = clips.indexOfFirst { it.id == clipId }
        if (index == -1) return clips to null

        val originalClip = clips[index]
        val duplicate = originalClip.copy(id = UUID.randomUUID().toString())

        val updated = clips.toMutableList()
        updated.add(index + 1, duplicate)

        return updated to duplicate.id
    }

    // 3. TOGGLE REVERSE MARK
    fun toggleReverseClip(
        clips: List<TimelineClip>,
        clipId: String
    ): List<TimelineClip> {
        return clips.map { clip ->
            if (clip.id == clipId) clip.copy(isReversed = !clip.isReversed) else clip
        }
    }

    // 4. UPDATE SPEED
    fun updateClipSpeed(
        clips: List<TimelineClip>,
        clipId: String,
        newSpeed: Float
    ): List<TimelineClip> {
        if (newSpeed <= 0f) return clips

        return clips.map { clip ->
            if (clip.id == clipId) clip.copy(speed = newSpeed.coerceIn(0.25f, 4f)) else clip
        }
    }

    // 5. DELETE CLIP
    fun deleteClip(
        clips: List<TimelineClip>,
        clipId: String
    ): List<TimelineClip> {
        return clips.filterNot { it.id == clipId }
    }

    // 6. TRIM CLIP
    fun trimClip(
        clips: List<TimelineClip>,
        clipId: String,
        newStartMs: Long,
        newEndMs: Long
    ): List<TimelineClip> {
        if (newEndMs <= newStartMs + 200L) return clips

        return clips.map { clip ->
            if (clip.id == clipId) {
                clip.copy(startMs = newStartMs, endMs = newEndMs)
            } else {
                clip
            }
        }
    }

    fun moveClip(
        clips: List<TimelineClip>,
        clipId: String,
        newStartMs: Long
    ): List<TimelineClip> {
        val safeStart = newStartMs.coerceAtLeast(0L)
        return clips.map { clip ->
            if (clip.id == clipId) {
                val duration = (clip.endMs - clip.startMs).coerceAtLeast(0L)
                clip.copy(startMs = safeStart, endMs = safeStart + duration)
            } else {
                clip
            }
        }
    }

    fun updateVolume(
        clips: List<TimelineClip>,
        clipId: String,
        volume: Float
    ): List<TimelineClip> {
        return clips.map { clip ->
            if (clip.id == clipId) clip.copy(volume = volume.coerceIn(0f, 1f)) else clip
        }
    }

    fun muteClip(
        clips: List<TimelineClip>,
        clipId: String,
        muted: Boolean
    ): List<TimelineClip> {
        return clips.map { clip ->
            if (clip.id == clipId) clip.copy(isMuted = muted) else clip
        }
    }

    // 7. MEDIA3 TRANSFORMER EXPORT
    @OptIn(UnstableApi::class)
    fun exportProject(
        clips: List<TimelineClip>,
        outputFile: File,
        onCompleted: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        if (clips.isEmpty()) {
            onError("No clips to export")
            return
        }

        if (clips.any { it.isReversed }) {
            onError(
                "Reverse export is not implemented yet. " +
                    "Please turn off Reverse before exporting."
            )
            return
        }

        try {
            val editedItems = clips.map { clip ->
                val mediaItem = MediaItem.Builder()
                    .setUri(clip.uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.startMs)
                            .setEndPositionMs(clip.endMs)
                            .build()
                    )
                    .build()

                val videoEffects = mutableListOf<Effect>()
                val audioProcessors = mutableListOf<AudioProcessor>()

                if (clip.speed != 1.0f) {
                    videoEffects.add(SpeedChangeEffect(clip.speed))
                    val sonic = SonicAudioProcessor().apply {
                        setSpeed(clip.speed)
                    }
                    audioProcessors.add(sonic)
                }

                EditedMediaItem.Builder(mediaItem)
                    .setEffects(Effects(audioProcessors, videoEffects))
                    .build()
            }

            val sequence = EditedMediaItemSequence(editedItems)
            val composition = Composition.Builder(listOf(sequence)).build()

            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(
                        composition: Composition,
                        exportResult: ExportResult
                    ) {
                        onCompleted(outputFile)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        onError(exportException.message ?: "Export failed")
                    }
                })
                .build()

            transformer.start(composition, outputFile.absolutePath)
        } catch (e: Exception) {
            onError(e.message ?: "Unable to start export")
        }
    }
}
