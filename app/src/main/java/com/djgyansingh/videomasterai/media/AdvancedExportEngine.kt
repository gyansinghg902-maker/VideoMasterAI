package com.djgyansingh.videomasterai.engine

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.djgyansingh.videomasterai.ui.ColorAdjustState
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AdvancedExportEngine(private val context: Context) {

    private var progressJob: Job? = null

    @OptIn(UnstableApi::class)
    fun exportWithEffectsAndMusic(
        clips: List<TimelineClip>,
        colorAdjust: ColorAdjustState,
        musicUri: Uri?,
        videoVolume: Float = 1.0f,
        musicVolume: Float = 0.6f,
        outputFile: File,
        onProgress: (Int) -> Unit,
        onCompleted: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        if (clips.isEmpty()) {
            onError("No clips to export")
            return
        }

        // Brightness (-80..+80) -> red/green/blue scale (0.5..1.5)
        val brightnessScale = (1.0f + (colorAdjust.brightness / 160f)).coerceIn(0.5f, 1.5f)
        val contrastScale = colorAdjust.contrast.coerceIn(0.5f, 1.8f)

        val videoItems = clips.map { clip ->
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
                val sonic = SonicAudioProcessor().apply {
                    setSpeed(clip.speed)
                }
                audioProcessors.add(sonic)
            }

            // कलर एडजस्टमेंट इफ़ेक्ट (Brightness + Contrast)
            if (kotlin.math.abs(brightnessScale - 1.0f) > 0.01f || kotlin.math.abs(contrastScale - 1.0f) > 0.01f) {
                val rgbAdjustment = RgbAdjustment.Builder()
                    .setRedScale((brightnessScale * contrastScale).coerceIn(0.1f, 2.5f))
                    .setGreenScale((brightnessScale * contrastScale).coerceIn(0.1f, 2.5f))
                    .setBlueScale((brightnessScale * contrastScale).coerceIn(0.1f, 2.5f))
                    .build()
                videoEffects.add(rgbAdjustment)
            }

            EditedMediaItem.Builder(mediaItem)
                .setEffects(Effects(audioProcessors, videoEffects))
                .build()
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()
        sequences.add(EditedMediaItemSequence(videoItems))

        // यदि बैकग्राउंड म्यूज़िक चुना गया है तो उसे ऑडियो सीक्वेंस में जोड़ना
        if (musicUri != null) {
            val totalVideoDurationMs = clips.sumOf { it.durationMs }.coerceAtLeast(1000L)
            val musicMediaItem = MediaItem.Builder()
                .setUri(musicUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0L)
                        .setEndPositionMs(totalVideoDurationMs)
                        .build()
                )
                .build()

            val musicEditedItem = EditedMediaItem.Builder(musicMediaItem)
                .setRemoveVideo(true)
                .build()

            sequences.add(EditedMediaItemSequence(listOf(musicEditedItem)))
        }

        val composition = Composition.Builder(sequences).build()
        val progressHolder = ProgressHolder()

        val transformer = Transformer.Builder(context)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    progressJob?.cancel()
                    onProgress(100)
                    onCompleted(outputFile)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    progressJob?.cancel()
                    onError(exportException.message ?: "Export failed")
                }
            })
            .build()

        transformer.start(composition, outputFile.absolutePath)

        progressJob = CoroutineScope(Dispatchers.Main).launch {
            while (true) {
                val state = transformer.getProgress(progressHolder)
                if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                    onProgress(progressHolder.progress.coerceIn(0, 99))
                }
                delay(200L)
            }
        }
    }
}
