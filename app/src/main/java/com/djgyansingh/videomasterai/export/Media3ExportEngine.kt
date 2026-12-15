
@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.export

import android.content.Context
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

        try {
            val outputDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)
                    ?: context.filesDir,
                "VideoMasterAI"
            )

            if (!outputDir.exists() && !outputDir.mkdirs()) {
                callback.onError("Output folder nahi ban paya.")
                return
            }

            val outputFile = File(
                outputDir,
                "VMAI_${System.currentTimeMillis()}.mp4"
            )

            val presentation = Presentation.createForWidthAndHeight(
                resolution.width,
                resolution.height,
                Presentation.LAYOUT_SCALE_TO_FIT
            )

            val editedItems = clips.map { clip ->
                val mediaBuilder = MediaItem.Builder()
                    .setUri(clip.uri)

                if (clip.trimEndMs > clip.trimStartMs) {
                    mediaBuilder.setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(
                                clip.trimStartMs.coerceAtLeast(0L)
                            )
                            .setEndPositionMs(clip.trimEndMs)
                            .build()
                    )
                }

                val volume = clip.volume.coerceIn(0f, 1f)
                val muteAudio = clip.isMuted || volume <= 0f

                val effects = Effects(
                    if (muteAudio) {
                        emptyList()
                    } else {
                        listOf(GainAudioProcessor(volume))
                    },
                    listOf(presentation)
                )

                EditedMediaItem.Builder(mediaBuilder.build())
                    .setRemoveAudio(muteAudio)
                    .setEffects(effects)
                    .build()
            }

            val sequence = EditedMediaItemSequence.Builder(
                editedItems
            ).build()

            val composition = Composition.Builder(
                listOf(sequence)
            ).build()

            val bitrate = when (resolution.name) {
                "SD_480" -> 2_500_000
                "HD_720" -> 5_000_000
                "FHD_1080" -> 10_000_000
                "QHD_1440" -> 18_000_000
                "UHD_4K" -> 35_000_000
                else -> 8_000_000
            }

            val encoderSettings = VideoEncoderSettings.Builder()
                .setBitrate(bitrate)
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
                        callback.onCompleted(outputFile)
                    }

                    override fun onError(
                        composition: Composition,
                        exportResult: ExportResult,
                        exportException: ExportException
                    ) {
                        outputFile.delete()
                        callback.onError(
                            exportException.message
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

        } catch (e: Exception) {
            callback.onError(
                e.localizedMessage ?: "Export start nahi ho paya."
            )
        }
    }
}
