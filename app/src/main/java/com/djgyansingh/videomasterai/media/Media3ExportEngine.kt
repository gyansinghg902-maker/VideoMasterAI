
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.media

import android.content.Context
import android.net.Uri
import android.os.Environment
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
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.ProgressHolder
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

        val validClips = clips.filter {
            it.isValid &&
                it.uri != Uri.EMPTY &&
                it.trimEndMs > it.trimStartMs
        }

        if (validClips.isEmpty()) {
            callback.onError("Valid video clip nahi mili.")
            return
        }

        val appContext = context.applicationContext

        try {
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
                callback.onError(
                    "Output folder nahi ban paya."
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

            val baseName =
                if (safeName.endsWith(".mp4", true)) {
                    safeName.removeSuffix(".mp4")
                } else {
                    safeName
                }

            var outputFile = File(
                outputDirectory,
                "$baseName.mp4"
            )

            if (outputFile.exists()) {
                outputFile = File(
                    outputDirectory,
                    "${baseName}_${System.currentTimeMillis()}.mp4"
                )
            }

            activeOutputFile = outputFile
            activeCallback = callback

            val targetFps = config.fps.coerceIn(12, 120)

            val presentation =
                Presentation.createForWidthAndHeight(
                    resolution.width,
                    resolution.height,
                    Presentation.LAYOUT_SCALE_TO_FIT
                )

            // FrameDropEffect controls output frame dropping.
            // It cannot create interpolated frames above source FPS.
            val videoEffects = listOf(
                FrameDropEffect.createDefaultFrameDropEffect(
                    targetFps.toFloat()
                ),
                presentation
            )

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

                val volume =
                    clip.volume.coerceIn(0f, 2f)

                val muted =
                    !config.includeAudio ||
                    clip.isMuted ||
                    volume <= 0f

                val audioProcessors =
                    mutableListOf<AudioProcessor>()

                if (!muted && volume != 1f) {

                    val matrix =
                        ChannelMixingMatrix(
                            2,
                            2,
                            floatArrayOf(
                                volume, 0f,
                                0f, volume
                            )
                        )

                    audioProcessors.add(
                        ChannelMixingAudioProcessor().apply {
                            putChannelMixingMatrix(matrix)
                        }
                    )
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

            val sequence =
                EditedMediaItemSequence.Builder(
                    editedItems
                ).build()

            val composition =
                Composition.Builder(
                    listOf(sequence)
                ).build()

            val videoBitrate =
                config.videoBitrateMbps
                    .coerceIn(1, 100)
                    .times(1_000_000)
                    .coerceIn(
                        1_000_000,
                        50_000_000
                    )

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

            val transformer =
                Transformer.Builder(appContext)
                    .setVideoMimeType(
                        MimeTypes.VIDEO_H264
                    )
                    .setAudioMimeType(
                        MimeTypes.AUDIO_AAC
                    )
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
                                    outputFile.exists() &&
                                    outputFile.length() > 0L
                                ) {
                                    callback.onProgress(100)
                                    callback.onCompleted(
                                        outputFile
                                    )
                                } else {
                                    callback.onError(
                                        "Export file nahi mili."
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

    fun updateExportProgress() {

        val transformer = activeTransformer ?: return
        val callback = activeCallback ?: return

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
            // Progress polling failure does not stop export.
        }
    }

    @Synchronized
    private fun outputFileCleanup(
        generation: Long
    ) {
        if (generation != exportGeneration) return

        activeOutputFile?.delete()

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
