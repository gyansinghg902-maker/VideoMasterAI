package com.djgyansingh.videomasterai.engine

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.audio.AudioProcessor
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs

@OptIn(UnstableApi::class)
class AdvancedExportEngine(private val context: Context) {

    private var progressJob: Job? = null

    fun exportWithEffectsAndMusic(
        clips: List<TimelineClip>,
        colorAdjust: ColorAdjustState,
        overlayText: String = "",
        textPosX: Float = 0f,
        textPosY: Float = 0f,
        musicUri: Uri? = null,
        outputFile: File,
        onProgress: (Int) -> Unit,
        onCompleted: (File) -> Unit,
        onError: (String) -> Unit
    ) {
        if (clips.isEmpty()) {
            onError("कोई वीडियो क्लिप Export के लिए उपलब्ध नहीं है।")
            return
        }

        if (outputFile.parentFile?.exists() == false &&
            outputFile.parentFile?.mkdirs() == false
        ) {
            onError("Export फ़ोल्डर नहीं बनाया जा सका।")
            return
        }

        progressJob?.cancel()

        try {
            val brightnessScale =
                (1.0f + (colorAdjust.brightness / 160f)).coerceIn(0.5f, 1.5f)

            val contrastScale =
                colorAdjust.contrast.coerceIn(0.5f, 1.8f)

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
                val audioProcessors = mutableListOf<AudioProcessor>()

                if (clip.speed != 1.0f) {
                    videoEffects.add(SpeedChangeEffect(clip.speed))
                    audioProcessors.add(
                        SonicAudioProcessor().apply {
                            setSpeed(clip.speed)
                        }
                    )
                }

                if (
                    abs(brightnessScale - 1.0f) > 0.01f ||
                    abs(contrastScale - 1.0f) > 0.01f
                ) {
                    val rgbScale =
                        (brightnessScale * contrastScale).coerceIn(0.1f, 2.5f)

                    videoEffects.add(
                        RgbAdjustment.Builder()
                            .setRedScale(rgbScale)
                            .setGreenScale(rgbScale)
                            .setBlueScale(rgbScale)
                            .build()
                    )
                }

                TextBurnEffect.buildOverlayEffect(
                    overlayText = overlayText,
                    normalizedX = textPosX,
                    normalizedY = textPosY
                )?.let { videoEffects.add(it) }

                EditedMediaItem.Builder(mediaItem)
                    .setEffects(Effects(audioProcessors, videoEffects))
                    .build()
            }

            val sequences = mutableListOf<EditedMediaItemSequence>()
            sequences.add(EditedMediaItemSequence(videoItems))

            if (musicUri != null) {
                val totalVideoDurationMs =
                    clips.sumOf { it.durationMs }.coerceAtLeast(1000L)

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

                sequences.add(
                    EditedMediaItemSequence(listOf(musicEditedItem))
                )
            }

            val composition = Composition.Builder(sequences).build()
            val progressHolder = ProgressHolder()

            val transformer = Transformer.Builder(context)
                .addListener(object : Transformer.Listener {

                    override fun onCompleted(
                        composition: Composition,
                        exportResult: ExportResult
                    ) {
                        progressJob?.cancel()

                        if (outputFile.exists() && outputFile.length() > 0L) {
                            onProgress(100)
                            onCompleted(outputFile)
                        } else {
                            onError("Export पूरा हुआ, लेकिन Output वीडियो फ़ाइल नहीं मिली।")
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        progressJob?.cancel()

                        onError(
                            Media3SafeRunner.readableErrorMessage(
                                exportException
                            )
                        )
                    }
                })
                .build()

            transformer.start(composition, outputFile.absolutePath)

            progressJob = CoroutineScope(Dispatchers.Main).launch {
                while (isActive) {
                    val state = transformer.getProgress(progressHolder)

                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress(
                            progressHolder.progress.coerceIn(0, 99)
                        )
                    }

                    delay(200L)
                }
            }

        } catch (exportException: ExportException) {
            progressJob?.cancel()

            onError(
                Media3SafeRunner.readableErrorMessage(exportException)
            )
        } catch (exception: Exception) {
            progressJob?.cancel()

            onError(
                exception.localizedMessage ?: "Export शुरू नहीं किया जा सका।"
            )
        }
    }
}
