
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
import com.djgyansingh.videomasterai.model.TimelineClip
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
    private val scope = CoroutineScope(Dispatchers.Main)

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

        val parent = outputFile.parentFile
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            onError("Export फ़ोल्डर नहीं बनाया जा सका।")
            return
        }

        progressJob?.cancel()

        try {
            val brightnessScale =
                (1f + colorAdjust.brightness / 160f).coerceIn(0.5f, 1.5f)

            val contrastScale =
                colorAdjust.contrast.coerceIn(0.5f, 1.8f)

            val videoItems = clips.map { clip ->

                val startMs = clip.trimStartMs.coerceAtLeast(0L)
                val endMs = clip.trimEndMs

                require(endMs > startMs) {
                    "Invalid clip duration: ${clip.id}"
                }

                val speed = clip.speed.coerceIn(0.25f, 4f)

                val mediaItem = MediaItem.Builder()
                    .setUri(clip.uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(startMs)
                            .setEndPositionMs(endMs)
                            .build()
                    )
                    .build()

                val videoEffects = mutableListOf<Effect>()
                val audioProcessors = mutableListOf<AudioProcessor>()

                if (abs(speed - 1f) > 0.01f) {
                    videoEffects.add(SpeedChangeEffect(speed))

                    audioProcessors.add(
                        SonicAudioProcessor().apply {
                            setSpeed(speed)
                        }
                    )
                }

                if (
                    abs(brightnessScale - 1f) > 0.01f ||
                    abs(contrastScale - 1f) > 0.01f
                ) {
                    val scale =
                        (brightnessScale * contrastScale).coerceIn(0.1f, 2.5f)

                    videoEffects.add(
                        RgbAdjustment.Builder()
                            .setRedScale(scale)
                            .setGreenScale(scale)
                            .setBlueScale(scale)
                            .build()
                    )
                }

                TextBurnEffect.buildOverlayEffect(
                    overlayText,
                    textPosX,
                    textPosY
                )?.let {
                    videoEffects.add(it)
                }

                val muted = clip.isMuted || clip.volume <= 0f

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(muted)
                    .setEffects(
                        Effects(audioProcessors, videoEffects)
                    )
                    .build()
            }

            val sequences = mutableListOf<EditedMediaItemSequence>()

            sequences.add(
                EditedMediaItemSequence.Builder(videoItems).build()
            )

            if (musicUri != null) {
                val totalDuration = clips.sumOf {
                    ((it.trimEndMs - it.trimStartMs)
                        .coerceAtLeast(0L) / it.speed.coerceAtLeast(0.01f))
                        .toLong()
                }.coerceAtLeast(1000L)

                val musicItem = MediaItem.Builder()
                    .setUri(musicUri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(0L)
                            .setEndPositionMs(totalDuration)
                            .build()
                    )
                    .build()

                val musicEditedItem =
                    EditedMediaItem.Builder(musicItem)
                        .setRemoveVideo(true)
                        .build()

                sequences.add(
                    EditedMediaItemSequence.Builder(listOf(musicEditedItem)).build()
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
                            onError("Output वीडियो फ़ाइल नहीं मिली।")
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

            progressJob = scope.launch {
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

        } catch (exception: Exception) {
            progressJob?.cancel()
            onError(
                if (exception is ExportException) {
                    Media3SafeRunner.readableErrorMessage(exception)
                } else {
                    exception.localizedMessage
                        ?: "Export शुरू नहीं किया जा सका।"
                }
            )
        }
    }
}
