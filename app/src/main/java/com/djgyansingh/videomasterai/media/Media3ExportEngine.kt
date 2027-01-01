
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
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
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
    private var exportGeneration: Long = 0L

    @Synchronized
    fun cancelExport() {
        exportGeneration++
        cancelled.set(true)

        runCatching {
            activeTransformer?.cancel()
        }

        runCatching {
            activeOutputFile?.delete()
        }

        activeTransformer = null
        activeOutputFile = null
        activeCallback = null
    }

    private fun buildVideoEffects(
        config: ExportConfig,
        resolution: ExportResolution
    ): List<Effect> {

        val effects = mutableListOf<Effect>()

        val brightness = config.brightness
            .coerceIn(-1f, 1f)

        val contrast = config.contrast
            .coerceIn(-1f, 1f)

        val saturation = config.saturation
            .coerceIn(-100f, 100f)

        val filterName = config.filterPreset
            .toString()
            .lowercase()

        when (filterName) {
            "mono", "black_white", "grayscale" -> {
                effects.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(-100f)
                        .build()
                )
            }

            "warm" -> {
                effects.add(
                    HslAdjustment.Builder()
                        .adjustHue(8f)
                        .adjustSaturation(8f)
                        .adjustLightness(2f)
                        .build()
                )
            }

            "vintage" -> {
                effects.add(
                    HslAdjustment.Builder()
                        .adjustHue(-8f)
                        .adjustSaturation(-20f)
                        .adjustLightness(3f)
                        .build()
                )
            }

            "cinema", "cinematic" -> {
                effects.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(-18f)
                        .adjustLightness(-3f)
                        .build()
                )
                effects.add(Contrast(0.15f))
            }

            "vivid" -> {
                effects.add(
                    HslAdjustment.Builder()
                        .adjustSaturation(25f)
                        .build()
                )
            }

            "bright" -> {
                effects.add(Brightness(0.12f))
            }
        }

        if (brightness != 0f) {
            effects.add(Brightness(brightness))
        }

        if (contrast != 0f) {
            effects.add(Contrast(contrast))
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
                config.resolution.width,
                config.resolution.height,
                Presentation.LAYOUT_SCALE_TO_FIT
            )
        )

        return effects
    }

    private fun createAudioProcessors(
        volume: Float,
        muted: Boolean
    ): List<AudioProcessor> {

        if (muted || volume <= 0f || volume == 1f) {
            return emptyList()
        }

        val safeVolume = volume.coerceIn(0f, 2f)

        val stereoMatrix = ChannelMixingMatrix(
            2,
            2,
            floatArrayOf(
                safeVolume, 0f,
                0f, safeVolume
            )
        )

        val processor = ChannelMixingAudioProcessor().apply {
            putChannelMixingMatrix(stereoMatrix)
        }

        return listOf(processor)
    }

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
            callback.onError("Export ke liye video nahi hai.")
            return
        }

        val validClips = clips.filter { clip ->
            clip.isValid &&
                clip.uri != Uri.EMPTY &&
                clip.trimStartMs >= 0L &&
                clip.trimEndMs > clip.trimStartMs
        }

        if (validClips.isEmpty()) {
            callback.onError("Koi valid video clip nahi mili.")
            return
        }

        val appContext = context.applicationContext

        try {
            val outputBase = appContext.getExternalFilesDir(
                Environment.DIRECTORY_MOVIES
            ) ?: appContext.filesDir

            val outputDirectory = File(
                outputBase,
                "VideoMasterAI"
            )

            if (!outputDirectory.exists() &&
                !outputDirectory.mkdirs()
            ) {
                callback.onError(
                    "Export folder create nahi ho paya."
                )
                return
            }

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

            val requestedName =
                if (safeName.endsWith(".mp4", true)) {
                    safeName
                } else {
                    "$safeName.mp4"
                }

            var outputFile = File(
                outputDirectory,
                requestedName
            )

            if (outputFile.exists()) {
                val nameWithoutExtension =
                    requestedName.removeSuffix(".mp4")

                outputFile = File(
                    outputDirectory,
                    "${nameWithoutExtension}_${System.currentTimeMillis()}.mp4"
                )
            }

            activeOutputFile = outputFile
            activeCallback = callback

            val effectiveResolution = config.resolution

            val targetFps = config.frameRate.fps
                .coerceIn(24, 60)

            val videoEffects = buildVideoEffects(
                config,
                effectiveResolution
            ).toMutableList()

            videoEffects.add(
                0,
                FrameDropEffect.createDefaultFrameDropEffect(
                    targetFps.toFloat()
                )
            )

            val editedItems = validClips.map { clip ->

                val mediaItem = MediaItem.Builder()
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

                val volume = clip.volume
                    .takeIf { it.isFinite() }
                    ?.coerceIn(0f, 2f)
                    ?: 1f

                val muted =
                    !config.includeAudio ||
                    clip.isMuted ||
                    volume <= 0f

                val audioProcessors = createAudioProcessors(
                    volume,
                    muted
                )

                val itemEffects = Effects(
                    audioProcessors,
                    videoEffects
                )

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(muted)
                    .setEffects(itemEffects)
                    .build()
            }

            val sequence = EditedMediaItemSequence.Builder(
                editedItems
            ).build()

            val composition = Composition.Builder(
                listOf(sequence)
            ).build()

            val requestedVideoBitrate =
                config.videoBitrateMbps
                    .takeIf { it in 1..100 }
                    ?.toLong()
                    ?.times(1_000_000L)
                    ?: effectiveResolution.bitrate.toLong()

            val videoBitrate = requestedVideoBitrate
                .coerceIn(
                    1_000_000L,
                    50_000_000L
                )
                .toInt()

            val audioBitrate = (
                config.audioBitrateKbps
                    .coerceIn(64, 512) * 1_000
                )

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

            val transformer =
                Transformer.Builder(appContext)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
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
                                    outputFile.delete()
                                    return
                                }

                                val fileIsValid =
                                    outputFile.exists() &&
                                    outputFile.length() > 0L

                                if (fileIsValid) {
                                    callback.onProgress(100)
                                    callback.onCompleted(outputFile)
                                } else {
                                    callback.onError(
                                        "Export file create nahi hui."
                                    )
                                    outputFile.delete()
                                }

                                clearActiveExport(generation)
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                outputFile.delete()

                                if (
                                    !cancelled.get() &&
                                    generation == exportGeneration
                                ) {
                                    callback.onError(
                                        exportException.localizedMessage
                                            ?: "Video export failed."
                                    )
                                }

                                clearActiveExport(generation)
                            }
                        }
                    )
                    .build()

            activeTransformer = transformer

            callback.onProgress(1)

            transformer.start(
                composition,
                outputFile.absolutePath
            )

        } catch (error: Exception) {

            runCatching {
                activeOutputFile?.delete()
            }

            clearActiveExport(generation)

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

    fun updateExportProgress() {
        val transformer = activeTransformer ?: return
        val callback = activeCallback ?: return

        if (cancelled.get()) return

        try {
            val progressHolder = ProgressHolder()

            val progressState =
                transformer.getProgress(progressHolder)

            if (
                progressState ==
                Transformer.PROGRESS_STATE_AVAILABLE
            ) {
                callback.onProgress(
                    progressHolder.progress.coerceIn(0, 99)
                )
            }
        } catch (_: Exception) {
            // Progress polling error should not stop export.
        }
    }

    @Synchronized
    private fun clearActiveExport(generation: Long) {
        if (generation != exportGeneration) return

        activeTransformer = null
        activeOutputFile = null
        activeCallback = null
    }
}
