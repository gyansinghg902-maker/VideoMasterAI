
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.media

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.Handler
import android.os.Looper
import androidx.media3.common.C
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SpeedProvider
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.ScaleAndRotateTransformation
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
import kotlin.math.abs

object Media3ExportEngine {

    interface ExportCallback {
        fun onProgress(progress: Int)
        fun onCompleted(file: File)
        fun onError(message: String)
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val cancelled = AtomicBoolean(false)

    @Volatile
    private var generation = 0L

    @Volatile
    private var activeTransformer: Transformer? = null

    @Volatile
    private var activeOutputFile: File? = null

    @Volatile
    private var activeCallback: ExportCallback? = null

    private fun isCurrent(id: Long): Boolean =
        !cancelled.get() && id == generation

    private fun postProgress(
        callback: ExportCallback,
        value: Int,
        id: Long
    ) {
        mainHandler.post {
            if (isCurrent(id)) {
                callback.onProgress(value.coerceIn(0, 100))
            }
        }
    }

    private fun postError(
        callback: ExportCallback,
        message: String,
        id: Long
    ) {
        mainHandler.post {
            if (isCurrent(id)) {
                callback.onError(message)
            }
        }
    }

    @Synchronized
    fun cancelExport() {
        generation++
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
        config: ExportConfig = ExportConfig(
            resolution = resolution
        )
    ) {
        cancelExport()

        val id = generation
        cancelled.set(false)

        val appContext = context.applicationContext

        fun fail(message: String) {
            postError(callback, message, id)
            clearActiveExport(id)
        }

        if (clips.isEmpty()) {
            fail("Export ke liye video clips nahi hain.")
            return
        }

        if (config.resolution != resolution) {
            fail("Export resolution mismatch.")
            return
        }

        if (
            config.fps !in listOf(24, 30, 60) ||
            config.fps != config.frameRate.fps ||
            config.bitrateMbps != config.videoBitrateMbps ||
            config.videoBitrateBps !in 1_000_000..50_000_000 ||
            config.audioBitrateBps !in 64_000..512_000 ||
            !config.masterVolume.isFinite() ||
            config.masterVolume !in 0f..2f
        ) {
            fail("Invalid export settings.")
            return
        }

        val validClips = clips.filter { clip ->
            clip.isValid &&
                clip.uri != Uri.EMPTY &&
                clip.trimStartMs >= 0L &&
                clip.trimEndMs > clip.trimStartMs &&
                clip.trimEndMs <= clip.durationMs &&
                clip.speed.isFinite() &&
                clip.speed in 0.25f..4f &&
                clip.volume.isFinite() &&
                clip.volume in 0f..2f &&
                clip.rotation.isFinite()
        }

        if (validClips.isEmpty()) {
            fail("Koi valid video clip nahi mili.")
            return
        }

        val outputDir = File(
            appContext.getExternalFilesDir(
                Environment.DIRECTORY_MOVIES
            ) ?: appContext.filesDir,
            "VideoMasterAI"
        )

        if (!outputDir.exists() && !outputDir.mkdirs()) {
            fail("Export folder create nahi ho paya.")
            return
        }

        val safeName = config.outputFileName
            .trim()
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('.', '_', '-')
            .removeSuffix(".mp4")
            .take(80)
            .ifBlank { "VideoMasterAI_Export" }

        val candidate = File(outputDir, "$safeName.mp4")

        val outputFile = if (candidate.exists()) {
            File(
                outputDir,
                "${safeName}_${System.currentTimeMillis()}.mp4"
            )
        } else {
            candidate
        }

        activeOutputFile = outputFile
        activeCallback = callback

        try {
            val editedItems = validClips.map { clip ->

                val mediaItem = MediaItem.Builder()
                    .setUri(clip.uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs)
                            .setEndPositionMs(clip.trimEndMs)
                            .build()
                    )
                    .build()

                val volume = (
                    clip.volume * config.masterVolume
                ).coerceIn(0f, 2f)

                val removeAudio =
                    !config.includeAudio ||
                    !config.preserveOriginalAudio ||
                    clip.isMuted ||
                    volume <= 0f

                val audioProcessors =
                    mutableListOf<AudioProcessor>()

                if (!removeAudio && abs(volume - 1f) > 0.001f) {
                    val mixer = ChannelMixingAudioProcessor()

                    for (channels in 1..6) {
                        mixer.putChannelMixingMatrix(
                            ChannelMixingMatrix.createForConstantPower(
                                channels,
                                channels
                            ).scaleBy(volume)
                        )
                    }

                    audioProcessors.add(mixer)
                }

                val videoEffects = mutableListOf<Effect>()

                val totalRotation =
                    clip.rotation + config.rotationDegrees

                if (abs(totalRotation % 360f) > 0.001f) {
                    videoEffects.add(
                        ScaleAndRotateTransformation.Builder()
                            .setRotationDegrees(totalRotation)
                            .build()
                    )
                }

                if (config.allowFrameDrop) {
                    videoEffects.add(
                        FrameDropEffect.createDefaultFrameDropEffect(
                            config.effectiveFrameRate.fps.toFloat()
                        )
                    )
                }

                videoEffects.add(
                    Presentation.createForWidthAndHeight(
                        resolution.width,
                        resolution.height,
                        Presentation.LAYOUT_SCALE_TO_FIT
                    )
                )

                val speedProvider = object : SpeedProvider {
                    override fun getSpeed(
                        presentationTimeUs: Long
                    ): Float = clip.speed

                    override fun getNextSpeedChangeTimeUs(
                        timeUs: Long
                    ): Long = C.TIME_UNSET
                }

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(removeAudio)
                    .setFrameRate(config.effectiveFrameRate.fps)
                    .setSpeed(speedProvider)
                    .setEffects(
                        Effects(
                            audioProcessors,
                            videoEffects
                        )
                    )
                    .build()
            }

            val sequence = EditedMediaItemSequence.Builder(
                editedItems
            ).build()

            val composition = Composition.Builder(
                listOf(sequence)
            ).build()

            val encoderFactory =
                DefaultEncoderFactory.Builder(appContext)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(config.videoBitrateBps)
                            .build()
                    )
                    .setRequestedAudioEncoderSettings(
                        AudioEncoderSettings.Builder()
                            .setBitrate(config.audioBitrateBps)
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
                                if (!isCurrent(id)) {
                                    outputFile.delete()
                                    return
                                }

                                if (
                                    !outputFile.isFile ||
                                    outputFile.length() <= 0L
                                ) {
                                    fail("Export output file empty hai.")
                                    return
                                }

                                mainHandler.post {
                                    if (isCurrent(id)) {
                                        callback.onProgress(100)
                                        callback.onCompleted(outputFile)
                                    }
                                    clearActiveExport(id)
                                }
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                runCatching {
                                    outputFile.delete()
                                }

                                postError(
                                    callback,
                                    exportException.localizedMessage
                                        ?: "Video export failed.",
                                    id
                                )

                                clearActiveExport(id)
                            }
                        }
                    )
                    .build()

            activeTransformer = transformer

            postProgress(callback, 1, id)

            transformer.start(
                composition,
                outputFile.absolutePath
            )

        } catch (error: Exception) {
            runCatching {
                outputFile.delete()
            }

            fail(
                error.localizedMessage
                    ?: "Export start nahi ho paya."
            )
        }
    }

    fun updateExportProgress() {
        val transformer = activeTransformer ?: return
        val callback = activeCallback ?: return
        val id = generation

        if (!isCurrent(id)) return

        try {
            val holder = ProgressHolder()

            if (
                transformer.getProgress(holder) ==
                Transformer.PROGRESS_STATE_AVAILABLE
            ) {
                postProgress(
                    callback,
                    holder.progress.coerceIn(0, 99),
                    id
                )
            }
        } catch (_: Exception) {
            // Progress polling is best effort.
        }
    }

    @Synchronized
    private fun clearActiveExport(id: Long) {
        if (id != generation) return

        activeTransformer = null
        activeOutputFile = null
        activeCallback = null
    }
}
