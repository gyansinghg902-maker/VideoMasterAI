
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.media

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.effect.Brightness
import androidx.media3.effect.Contrast
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.transformer.AudioEncoderSettings
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.model.TimelineClip
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

object Media3ExportEngine {

    interface ExportCallback {
        fun onProgress(progress: Int)
        fun onCompleted(file: File)
        fun onError(message: String)
    }

    private var activeTransformer: Transformer? = null
    private var activeOutputFile: File? = null
    private var activeCallback: ExportCallback? = null

    private val cancelled = AtomicBoolean(false)

    @Volatile
    private var exportGeneration = 0L

    // ------------------------------------------------
    // VIDEO EFFECTS
    // ------------------------------------------------

    private fun buildVideoEffects(
        config: ExportConfig,
        resolution: ExportResolution
    ): List<Effect> {

        val effects = mutableListOf<Effect>()

        val brightness =
            config.brightness.coerceIn(-1f, 1f)

        val contrast =
            config.contrast.coerceIn(-1f, 1f)

        val saturation =
            config.saturation.coerceIn(-100f, 100f)

        when (config.filterPreset.trim().lowercase()) {

            "mono" -> {
                effects.add(
                    RgbFilter.createGrayscaleFilter()
                )
            }

            "warm" -> {
                effects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.12f)
                        .setGreenScale(1.04f)
                        .setBlueScale(0.90f)
                        .build()
                )
            }

            "vintage" -> {
                effects.add(
                    RgbAdjustment.Builder()
                        .setRedScale(1.08f)
                        .setGreenScale(0.98f)
                        .setBlueScale(0.88f)
                        .build()
                )

                effects.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(-20f)
                        .adjustLightness(3f)
                        .build()
                )
            }

            "cinema" -> {
                effects.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(-18f)
                        .adjustLightness(-3f)
                        .build()
                )

                effects.add(
                    Contrast(0.20f)
                )
            }

            "vivid" -> {
                effects.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(25f)
                        .build()
                )
            }

            "bright" -> {
                effects.add(
                    Brightness(0.12f)
                )
            }
        }

        if (brightness != 0f) {
            effects.add(
                Brightness(brightness)
            )
        }

        if (contrast != 0f) {
            effects.add(
                Contrast(contrast)
            )
        }

        if (saturation != 0f) {
            effects.add(
                HslAdjustment.Builder()
                    .adjustSaturation(saturation)
                    .build()
            )
        }

        effects.add(
            Presentation.createForWidthAndHeight(
                resolution.width,
                resolution.height,
                Presentation.LAYOUT_SCALE_TO_FIT
            )
        )

        return effects
    }

    // ------------------------------------------------
    // CANCEL EXPORT
    // ------------------------------------------------

    @Synchronized
    fun cancelExport() {

        exportGeneration++
        cancelled.set(true)

        runCatching {
            activeTransformer?.cancel()
        }

        activeOutputFile?.delete()

        activeTransformer = null
        activeOutputFile = null
        activeCallback = null
    }

    // ------------------------------------------------
    // START EXPORT
    // ------------------------------------------------

    @Synchronized
    fun export(
        context: Context,
        clips: List<TimelineClip>,
        resolution: ExportResolution,
        callback: ExportCallback,
        config: ExportConfig = ExportConfig(
            resolution = resolution
        )
    ) {

        cancelExport()

        val generation = exportGeneration
        cancelled.set(false)

        if (clips.isEmpty()) {
            callback.onError(
                "Export ke liye video nahi hai."
            )
            return
        }

        val validClips = clips.filter {
            it.isValid &&
                it.uri != Uri.EMPTY &&
                it.trimEndMs > it.trimStartMs
        }

        if (validClips.isEmpty()) {
            callback.onError(
                "Valid video clip nahi mili."
            )
            return
        }

        val appContext = context.applicationContext

        var outputFile: File? = null

        try {

            // OUTPUT DIRECTORY

            val baseDirectory =
                appContext.getExternalFilesDir(
                    Environment.DIRECTORY_MOVIES
                ) ?: appContext.filesDir

            val outputDirectory =
                File(baseDirectory, "VideoMasterAI")

            if (
                !outputDirectory.exists() &&
                !outputDirectory.mkdirs()
            ) {
                throw IllegalStateException(
                    "Output folder nahi ban paya."
                )
            }

            // SAFE FILE NAME

            val safeName = config.outputFileName
                .trim()
                .replace(
                    Regex("[^A-Za-z0-9._-]"),
                    "_"
                )
                .trim('.', '_', '-')
                .take(80)
                .ifBlank {
                    "VideoMasterAI_Export"
                }

            val baseName =
                if (safeName.endsWith(".mp4", true)) {
                    safeName.dropLast(4)
                } else {
                    safeName
                }

            var destination = File(
                outputDirectory,
                "$baseName.mp4"
            )

            if (destination.exists()) {
                destination = File(
                    outputDirectory,
                    "${baseName}_${System.currentTimeMillis()}.mp4"
                )
            }

            outputFile = destination

            activeOutputFile = destination
            activeCallback = callback

            // VIDEO EFFECTS

            val videoEffects =
                buildVideoEffects(
                    config = config,
                    resolution = resolution
                )

            // TIMELINE CLIPS

            val editedItems = validClips.map { clip ->

                val mediaItem =
                    MediaItem.Builder()
                        .setUri(clip.uri)
                        .setClippingConfiguration(
                            MediaItem.ClippingConfiguration.Builder()
                                .setStartPositionMs(
                                    clip.trimStartMs
                                )
                                .setEndPositionMs(
                                    clip.trimEndMs
                                )
                                .build()
                        )
                        .build()

                
                // AUDIO VOLUME — MONO से 5.1 CHANNEL तक
                val volume = clip.volume.coerceIn(0f, 2f)

                val muted =
                    !config.includeAudio ||
                    clip.isMuted ||
                    volume <= 0f

                val audioProcessors = mutableListOf<AudioProcessor>()

                if (!muted && volume != 1f) {
                    val mixer = ChannelMixingAudioProcessor()

                    // अलग-अलग input channel counts के लिए matrix
                    for (channelCount in 1..6) {
                        val matrixValues = FloatArray(
                            channelCount * channelCount
                        )

                        for (channel in 0 until channelCount) {
                            matrixValues[
                                channel * channelCount + channel
                            ] = volume
                        }

                        mixer.putChannelMixingMatrix(
                            ChannelMixingMatrix(
                                channelCount,
                                channelCount,
                                matrixValues
                            )
                        )
                    }

                    audioProcessors.add(mixer)
                }

                val effects = Effects(
                    audioProcessors,
                    videoEffects
                )

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(muted)
                    .setEffects(effects)
                    .build()
            }

            // COMPOSITION

            val sequence =
                EditedMediaItemSequence.Builder(
                    editedItems
                ).build()

            val composition =
                Composition.Builder(
                    listOf(sequence)
                ).build()

            // ENCODING SETTINGS

            val videoBitrate =
                config.videoBitrateMbps
                    .coerceIn(1, 50)
                    .times(1_000_000)

            val audioBitrate =
                config.audioBitrateKbps
                    .coerceIn(64, 512)
                    .times(1_000)

            val videoEncoderSettings =
                VideoEncoderSettings.Builder()
                    .setBitrate(videoBitrate)
                    .build()

            val audioEncoderSettings =
                AudioEncoderSettings.Builder()
                    .setBitrate(audioBitrate)
                    .build()

            val encoderFactory =
                DefaultEncoderFactory.Builder(appContext)
                    .setRequestedVideoEncoderSettings(
                        videoEncoderSettings
                    )
                    .setRequestedAudioEncoderSettings(
                        audioEncoderSettings
                    )
                    .build()

            // TRANSFORMER

            val transformer =
                Transformer.Builder(appContext)
                    .setVideoMimeType(
                        MimeTypes.VIDEO_H264
                    )
                    .setAudioMimeType(
                        MimeTypes.AUDIO_AAC
                    )
                    .setEncoderFactory(
                        encoderFactory
                    )
                    .addListener(
                        object : Transformer.Listener {

                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult
                            ) {

                                if (
                                    cancelled.get() ||
                                    generation != exportGeneration
                                ) {
                                    destination.delete()
                                    return
                                }

                                if (
                                    destination.exists() &&
                                    destination.length() > 0L
                                ) {

                                    callback.onProgress(100)

                                    callback.onCompleted(
                                        destination
                                    )

                                } else {

                                    destination.delete()

                                    callback.onError(
                                        "Export output empty hai."
                                    )
                                }

                                clearActiveExport(
                                    generation
                                )
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {

                                destination.delete()

                                if (
                                    !cancelled.get() &&
                                    generation == exportGeneration
                                ) {
                                    callback.onError(
                                        exportException.localizedMessage
                                            ?: "Video export failed."
                                    )
                                }

                                clearActiveExport(
                                    generation
                                )
                            }
                        }
                    )
                    .build()

            activeTransformer = transformer

            callback.onProgress(1)

            transformer.start(
                composition,
                destination.absolutePath
            )

        } catch (error: Exception) {

            outputFile?.delete()

            outputFileCleanup(generation)

            if (
                !cancelled.get() &&
                generation == exportGeneration
            ) {
                callback.onError(
                    error.localizedMessage
                        ?: "Export start nahi ho paya."
                )
            }
        }
    }

    // ------------------------------------------------
    // EXPORT PROGRESS
    // ------------------------------------------------

    fun updateExportProgress() {

        val transformer =
            activeTransformer ?: return

        val callback =
            activeCallback ?: return

        if (cancelled.get()) return

        try {

            val holder = ProgressHolder()

            val result =
                transformer.getProgress(holder)

            if (
                result ==
                Transformer.PROGRESS_STATE_AVAILABLE
            ) {
                callback.onProgress(
                    holder.progress.coerceIn(0, 99)
                )
            }

        } catch (_: Exception) {
            // Progress polling error does not stop export.
        }
    }

    // ------------------------------------------------
    // CLEANUP
    // ------------------------------------------------

    @Synchronized
    private fun outputFileCleanup(
        generation: Long
    ) {

        if (generation != exportGeneration) return

        activeTransformer = null
        activeOutputFile = null
        activeCallback = null
    }

    @Synchronized
    private fun clearActiveExport(
        generation: Long
    ) {

        if (generation != exportGeneration) return

        activeTransformer = null
        activeOutputFile = null
        activeCallback = null
    }
}
