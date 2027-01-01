
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.media

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.Looper
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.effect.FrameDropEffect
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
        exportGeneration += 1L
        cancelled.set(true)

        runCatching {
            activeTransformer?.cancel()
        }

        activeOutputFile?.let {
            runCatching { it.delete() }
        }

        activeTransformer = null
        activeOutputFile = null
        activeCallback = null
    }

    @Synchronized
    fun export(
        context: Context,
        clips: List<TimelineClip>,
        resolution: ExportResolution,
        callback: ExportCallback,
        config: ExportConfig =
            ExportConfig(resolution = resolution)
    ) {
        cancelExport()

        val generation = exportGeneration
        cancelled.set(false)

        if (clips.isEmpty()) {
            callback.onError(
                "Export ke liye video clip nahi hai."
            )
            return
        }

        val validClips = clips.filter { clip ->
            clip.isValid &&
                clip.uri != Uri.EMPTY &&
                clip.trimStartMs >= 0L &&
                clip.trimEndMs > clip.trimStartMs
        }

        if (validClips.isEmpty()) {
            callback.onError(
                "Koi valid video clip nahi mili. Clip trim range check karein."
            )
            return
        }

        val appContext = context.applicationContext

        val outputDir = File(
            appContext.getExternalFilesDir(
                Environment.DIRECTORY_MOVIES
            ) ?: appContext.filesDir,
            "VideoMasterAI"
        )

        if (!outputDir.exists() && !outputDir.mkdirs()) {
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

        val fileName =
            if (safeName.endsWith(".mp4", true)) {
                safeName
            } else {
                "$safeName.mp4"
            }

        val candidate = File(outputDir, fileName)

        val outputFile =
            if (candidate.exists()) {
                File(
                    outputDir,
                    "${candidate.nameWithoutExtension}_${System.currentTimeMillis()}.mp4"
                )
            } else {
                candidate
            }

        activeOutputFile = outputFile
        activeCallback = callback

        try {
            val targetFps = config.fps.coerceIn(12, 120)

            val videoEffects = listOf(
                FrameDropEffect.createDefaultFrameDropEffect(
                    targetFps.toFloat()
                ),
                Presentation.createForWidthAndHeight(
                    resolution.width,
                    resolution.height,
                    Presentation.LAYOUT_SCALE_TO_FIT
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

                val volume = clip.volume.coerceIn(
                    0f,
                    2f
                )

                val removeAudio =
                    !config.includeAudio ||
                    clip.isMuted ||
                    volume <= 0f

                val audioProcessors =
                    mutableListOf<AudioProcessor>()

                if (
                    !removeAudio &&
                    kotlin.math.abs(volume - 1f) > 0.001f
                ) {
                    val mixer =
                        ChannelMixingAudioProcessor()

                    mixer.putChannelMixingMatrix(
                        ChannelMixingMatrix(
                            1,
                            1,
                            floatArrayOf(volume)
                        )
                    )

                    mixer.putChannelMixingMatrix(
                        ChannelMixingMatrix(
                            2,
                            2,
                            floatArrayOf(
                                volume, 0f,
                                0f, volume
                            )
                        )
                    )

                    audioProcessors.add(mixer)
                }

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(removeAudio)
                    .setEffects(
                        Effects(
                            audioProcessors,
                            videoEffects
                        )
                    )
                    .build()
            }

            val sequence =
                EditedMediaItemSequence.Builder(
                    editedItems
                ).build()

            val composition =
                Composition.Builder(
                    listOf(sequence)
                ).build()

            val videoBitrate =
                (
                    config.videoBitrateMbps
                        .takeIf { it in 1..100 }
                        ?.times(1_000_000)
                        ?: resolution.bitrate
                ).coerceIn(
                    1_000_000,
                    50_000_000
                )

            val audioBitrate =
                config.audioBitrateKbps
                    .coerceIn(64, 512) * 1_000

            val encoderFactory =
                DefaultEncoderFactory.Builder(appContext)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(videoBitrate)
                            .build()
                    )
                    .setRequestedAudioEncoderSettings(
                        AudioEncoderSettings.Builder()
                            .setBitrate(audioBitrate)
                            .build()
                    )
                    .build()

            val transformer =
                Transformer.Builder(appContext)
                    .setLooper(Looper.getMainLooper())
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

                                if (
                                    outputFile.isFile &&
                                    outputFile.length() > 0L
                                ) {
                                    callback.onProgress(100)
                                    callback.onCompleted(outputFile)
                                } else {
                                    callback.onError(
                                        "Export complete hua, lekin output video file nahi mili."
                                    )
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
                outputFile.delete()
            }

            clearActiveExport(generation)

            if (
                !cancelled.get() &&
                generation == exportGeneration
            ) {
                callback.onError(
                    error.localizedMessage
                        ?: "Video export start nahi ho paya."
                )
            }
        }
    }

    fun updateExportProgress() {
        val transformer = activeTransformer ?: return
        val callback = activeCallback ?: return

        if (cancelled.get()) return

        try {
            val holder = ProgressHolder()

            if (
                transformer.getProgress(holder) ==
                Transformer.PROGRESS_STATE_AVAILABLE
            ) {
                callback.onProgress(
                    holder.progress.coerceIn(0, 99)
                )
            }

        } catch (_: Exception) {
            // Progress polling is best effort.
        }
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
