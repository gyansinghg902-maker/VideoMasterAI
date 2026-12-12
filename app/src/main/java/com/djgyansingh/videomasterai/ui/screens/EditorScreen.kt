package com.djgyansingh.videomasterai.engine

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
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
    val volume: Float = 1.0f
) {
    val durationMs: Long get() = ((endMs - startMs) / speed).toLong()
}

class VideoEditorEngine(private val context: Context) {

    // 1. SPLIT: प्लेहेड की मौजूदा पोज़िशन पर क्लिप को दो हिस्सों में काटना
    fun splitClipAt(clips: List<TimelineClip>, playheadMs: Long): List<TimelineClip> {
        var accumulatedTime = 0L
        val updatedClips = mutableListOf<TimelineClip>()

        for (clip in clips) {
            val clipEndOnTimeline = accumulatedTime + clip.durationMs
            if (playheadMs > accumulatedTime + 200 && playheadMs < clipEndOnTimeline - 200) {
                val offsetInClipMs = ((playheadMs - accumulatedTime) * clip.speed).toLong()
                val splitPointOriginalMs = clip.startMs + offsetInClipMs

                val firstHalf = clip.copy(id = UUID.randomUUID().toString(), endMs = splitPointOriginalMs)
                val secondHalf = clip.copy(id = UUID.randomUUID().toString(), startMs = splitPointOriginalMs)

                updatedClips.add(firstHalf)
                updatedClips.add(secondHalf)
            } else {
                updatedClips.add(clip)
            }
            accumulatedTime = clipEndOnTimeline
        }
        return updatedClips
    }

    // 2. SPEED: चुनी हुई क्लिप की स्पीड (0.5x, 1x, 1.5x, 2x) बदलना
    fun updateClipSpeed(clips: List<TimelineClip>, clipId: String, newSpeed: Float): List<TimelineClip> {
        return clips.map { if (it.id == clipId) it.copy(speed = newSpeed) else it }
    }

    // 3. DELETE: चुनी हुई क्लिप हटाना
    fun deleteClip(clips: List<TimelineClip>, clipId: String): List<TimelineClip> {
        return clips.filterNot { it.id == clipId }
    }

    // 4. MEDIA3 TRANSFORMER EXPORT: सभी कटी हुई क्लिप्स को जोड़कर 1080p MP4 बनाना
    @OptIn(UnstableApi::class)
    fun exportProject(
        clips: List<TimelineClip>,
        outputFile: File,
        onCompleted: (File) -> Unit,
        onError: (String) -> Unit
    ) {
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
            val audioProcessors = mutableListOf<androidx.media3.common.audio.AudioProcessor>()

            if (clip.speed != 1.0f) {
                videoEffects.add(SpeedChangeEffect(clip.speed))
                val sonic = SonicAudioProcessor().apply { setSpeed(clip.speed) }
                audioProcessors.add(sonic)
            }

            EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(audioProcessors, videoEffects))
                .build()
        }

        val sequence = EditedMediaItemSequence(editedItems)
        val composition = Composition.Builder(sequence).build()

        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    onCompleted(outputFile)
                }

                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                    onError(exportException.message ?: "Export failed")
                }
            })
            .build()

        transformer.start(composition, outputFile.absolutePath)
    }
}
