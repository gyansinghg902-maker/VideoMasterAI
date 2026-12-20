
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.export

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.djgyansingh.videomasterai.media.GainAudioProcessor
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.model.TimelineClip
import java.io.File

object Media3ExportEngine {

    interface ExportCallback {
        fun onProgress(progress: Int)
        fun onCompleted(file: File)
        fun onError(message: String)
    }

    fun export(
        context: Context,
        clips: List<TimelineClip>,
        resolution: ExportResolution,
        callback: ExportCallback
    ) {
        if (clips.isEmpty()) {
            callback.onError("Export karne ke liye video nahi hai.")
            return
        }

        val validClips = clips.filter { clip ->
            clip.uri != Uri.EMPTY &&
                clip.trimStartMs >= 0L &&
                clip.trimEndMs > clip.trimStartMs &&
                clip.volume.isFinite()
        }

        if (validClips.isEmpty()) {
            callback.onError("Koi valid video clip nahi mili.")
            return
        }

        var outputFile: File? = null

        try {
            val outputBase = context.getExternalFilesDir(
                Environment.DIRECTORY_MOVIES
            ) ?: context.filesDir

            val outputDir = File(outputBase, "VideoMasterAI")

            if (!outputDir.exists() && !outputDir.mkdirs()) {
                callback.onError("Output folder nahi ban paya.")
                return
            }

            outputFile = File(
                outputDir,
                "VMAI_${System.currentTimeMillis()}.mp4"
            )

            val presentation = Presentation.createForWidthAndHeight(
                resolution.width.coerceAtLeast(2),
                resolution.height.coerceAtLeast(2),
                Presentation.LAYOUT_SCALE_TO_FIT
            )

            val editedItems = validClips.map { clip ->

                val mediaItem = MediaItem.Builder()
                    .setUri(clip.uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(
                                clip.trimStartMs.coerceAtLeast(0L)
                            )
                            .setEndPositionMs(clip.trimEndMs)
                            .build()
                    )
                    .build()

                val volume = clip.volume.coerceIn(0f, 2f)
                val muted = clip.isMuted || volume <= 0f

                val audioProcessors = if (muted) {
                    emptyList()
                } else {
                    listOf(GainAudioProcessor(volume))
                }

                val effects = Effects(
                    audioProcessors,
                    listOf(presentation)
                )

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(muted)
                    .setEffects(effects)
                    .build()
            }

            val sequence = EditedMediaItemSequence.Builder(
                editedItems
            ).build()

            val composition = Composition.Builder(
                listOf(sequence)
            ).build()

            val encoderSettings = VideoEncoderSettings.Builder()
                .setBitrate(resolution.bitrate.coerceAtLeast(500_000))
                .build()

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(encoderSettings)
                .build()

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {

                    override fun onCompleted(
                        composition: Composition,
                        exportResult: ExportResult
                    ) {
                        callback.onProgress(100)

                        val completedFile = outputFile
                        if (completedFile != null && completedFile.exists()) {
                            callback.onCompleted(completedFile)
                        } else {
                            callback.onError(
                                "Export complete hua, lekin output file nahi mili."
                            )
                        }
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        outputFile?.delete()

                        callback.onError(
                            exportException.localizedMessage
                                ?: "Video export failed."
                        )
                    }
                })
                .build()

            callback.onProgress(5)

            transformer.start(
                composition,
                outputFile.absolutePath
            )

        } catch (exception: Exception) {
            outputFile?.delete()

            callback.onError(
                exception.localizedMessage
                    ?: "Export start nahi ho paya."
            )
        }
    }
}
