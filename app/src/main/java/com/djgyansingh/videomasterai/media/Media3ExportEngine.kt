
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.media

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.media3.common.Effect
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
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs

object Media3ExportEngine {

    interface ExportCallback {
        fun onProgress(progress: Int)
        fun onCompleted(file: File)
        fun onError(message: String)
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    private val saveExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var activeTransformer: Transformer? = null

    @Volatile
    private var activeOutputFile: File? = null

    @Volatile
    private var activeCallback: ExportCallback? = null

    private val cancelled = AtomicBoolean(false)

    @Volatile
    private var exportGeneration = 0L

    private fun isCurrent(generation: Long): Boolean {
        return !cancelled.get() &&
            generation == exportGeneration
    }

    private fun postProgress(
        callback: ExportCallback,
        progress: Int,
        generation: Long
    ) {
        mainHandler.post {
            if (isCurrent(generation)) {
                callback.onProgress(progress.coerceIn(0, 100))
            }
        }
    }

    private fun postError(
        callback: ExportCallback,
        message: String,
        generation: Long
    ) {
        mainHandler.post {
            if (isCurrent(generation)) {
                callback.onError(message)
            }
        }
    }

    @Synchronized
    fun cancelExport() {
        exportGeneration++
        cancelled.set(true)

        runCatching {
            activeTransformer?.cancel()
        }

        activeOutputFile?.let { file ->
            runCatching { file.delete() }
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
        // Stop the previous export and create a new generation.
        cancelExport()

        val generation = exportGeneration
        cancelled.set(false)

        val appContext = context.applicationContext

        fun fail(message: String) {
            postError(callback, message, generation)
            clearActiveExport(generation)
        }

        if (clips.isEmpty()) {
            fail("Export ke liye video clip nahi hai.")
            return
        }

        if (config.resolution != resolution) {
            fail("Export resolution aur config resolution match nahi karte.")
            return
        }

        if (
            config.fps !in 12..120 ||
            config.frameRate.fps != config.fps ||
            config.videoBitrateMbps !in 1..100 ||
            config.bitrateMbps != config.videoBitrateMbps ||
            config.audioBitrateKbps !in 64..512 ||
            !config.masterVolume.isFinite() ||
            config.masterVolume < 0f
        ) {
            fail("Export settings valid nahi hain.")
            return
        }

        val validClips = clips.filter { clip ->
            clip.isValid &&
                clip.uri != Uri.EMPTY &&
                clip.trimStartMs >= 0L &&
                clip.trimEndMs > clip.trimStartMs &&
                clip.trimEndMs <= clip.durationMs &&
                clip.volume.isFinite() &&
                clip.volume >= 0f
        }

        if (validClips.isEmpty()) {
            fail("Koi valid video clip nahi mili. Trim range check karein.")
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
            .take(80)
            .removeSuffix(".mp4")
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
            val targetFps = config.frameRate.fps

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
                        val matrix = ChannelMixingMatrix
                            .createForConstantPower(
                                channels,
                                channels
                            )
                            .scaleBy(volume)

                        mixer.putChannelMixingMatrix(matrix)
                    }

                    audioProcessors.add(mixer)
                }

                // Create a separate effect list for each clip.
                val videoEffects = mutableListOf<Effect>()

                if (config.allowFrameDrop) {
                    videoEffects.add(
                        FrameDropEffect.createDefaultFrameDropEffect(
                            targetFps.toFloat()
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

            val sequence = EditedMediaItemSequence.Builder(
                editedItems
            ).build()

            val composition = Composition.Builder(
                listOf(sequence)
            ).build()

            val videoBitrate = (
                config.videoBitrateMbps * 1_000_000
            ).coerceIn(1_000_000, 50_000_000)

            val audioBitrate = config.audioBitrateKbps * 1_000

            val encoderFactory = DefaultEncoderFactory.Builder(
                appContext
            )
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

            val transformer = Transformer.Builder(appContext)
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
                            if (!isCurrent(generation)) {
                                outputFile.delete()
                                return
                            }

                            if (
                                !outputFile.isFile ||
                                outputFile.length() <= 0L
                            ) {
                                fail("Export output video file nahi mili.")
                                return
                            }

                            if (config.saveToGallery) {
                                saveToGallery(
                                    context = appContext,
                                    file = outputFile,
                                    callback = callback,
                                    generation = generation
                                )
                            } else {
                                mainHandler.post {
                                    if (isCurrent(generation)) {
                                        callback.onProgress(100)
                                        callback.onCompleted(outputFile)
                                    }
                                    clearActiveExport(generation)
                                }
                            }
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            runCatching { outputFile.delete() }

                            val message =
                                exportException.localizedMessage
                                    ?: "Video export failed."

                            postError(
                                callback,
                                message,
                                generation
                            )

                            clearActiveExport(generation)
                        }
                    }
                )
                .build()

            activeTransformer = transformer

            postProgress(callback, 1, generation)

            transformer.start(
                composition,
                outputFile.absolutePath
            )

        } catch (error: Exception) {
            runCatching { outputFile.delete() }

            postError(
                callback,
                error.localizedMessage
                    ?: "Video export start nahi ho paya.",
                generation
            )

            clearActiveExport(generation)
        }
    }

    private fun saveToGallery(
        context: Context,
        file: File,
        callback: ExportCallback,
        generation: Long
    ) {
        saveExecutor.execute {
            var galleryUri: Uri? = null

            try {
                if (!isCurrent(generation)) {
                    return@execute
                }

                val values = ContentValues().apply {
                    put(
                        MediaStore.Video.Media.DISPLAY_NAME,
                        file.name
                    )
                    put(
                        MediaStore.Video.Media.MIME_TYPE,
                        "video/mp4"
                    )

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(
                            MediaStore.Video.Media.RELATIVE_PATH,
                            "${Environment.DIRECTORY_MOVIES}/VideoMasterAI"
                        )
                        put(
                            MediaStore.Video.Media.IS_PENDING,
                            1
                        )
                    }
                }

                val destinationUri =
                    context.contentResolver.insert(
                        MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                        values
                    ) ?: throw IllegalStateException(
                        "Gallery mein video create nahi ho paya."
                    )

                galleryUri = destinationUri

                context.contentResolver
                    .openOutputStream(destinationUri, "w")
                    .use { output ->
                        requireNotNull(output) {
                            "Gallery output stream nahi mila."
                        }

                        file.inputStream().use { input ->
                            input.copyTo(output)
                        }
                    }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val publishValues = ContentValues().apply {
                        put(
                            MediaStore.Video.Media.IS_PENDING,
                            0
                        )
                    }

                    val updated = context.contentResolver.update(
                        destinationUri,
                        publishValues,
                        null,
                        null
                    )

                    if (updated <= 0) {
                        throw IllegalStateException(
                            "Gallery video publish nahi ho paya."
                        )
                    }
                }

                if (!isCurrent(generation)) {
                    context.contentResolver.delete(
                        destinationUri,
                        null,
                        null
                    )
                    return@execute
                }

                mainHandler.post {
                    if (isCurrent(generation)) {
                        callback.onProgress(100)
                        callback.onCompleted(file)
                    }
                    clearActiveExport(generation)
                }

            } catch (error: Exception) {
                galleryUri?.let { uri ->
                    runCatching {
                        context.contentResolver.delete(
                            uri,
                            null,
                            null
                        )
                    }
                }

                mainHandler.post {
                    if (isCurrent(generation)) {
                        callback.onError(
                            "Gallery save failed: " +
                                (
                                    error.localizedMessage
                                        ?: "Unknown error"
                                )
                        )
                    }
                    clearActiveExport(generation)
                }
            }
        }
    }

    fun updateExportProgress() {
        val transformer = activeTransformer ?: return
        val callback = activeCallback ?: return
        val generation = exportGeneration

        if (!isCurrent(generation)) return

        try {
            val holder = ProgressHolder()

            if (
                transformer.getProgress(holder) ==
                Transformer.PROGRESS_STATE_AVAILABLE
            ) {
                postProgress(
                    callback,
                    holder.progress.coerceIn(0, 99),
                    generation
                )
            }
        } catch (_: Exception) {
            // Progress polling is best effort.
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
