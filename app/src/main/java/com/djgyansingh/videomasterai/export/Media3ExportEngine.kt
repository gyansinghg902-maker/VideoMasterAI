
package com.djgyansingh.videomasterai.export

import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItemSequence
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
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES),
                "VideoMasterAI"
            )

            if (!outputDir.exists()) {
                outputDir.mkdirs()
            }

            val outputFile = File(
                outputDir,
                "VMAI_${System.currentTimeMillis()}.mp4"
            )

            val editedItems = clips.map { clip ->
                val mediaItem = MediaItem.Builder()
                    .setUri(clip.uri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(clip.trimStartMs)
                            .setEndPositionMs(clip.trimEndMs)
                            .build()
                    )
                    .build()

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(clip.muted)
                    .build()
            }

            val sequence = EditedMediaItemSequence(editedItems)

            val height = resolution.shortSide
            val width = (height * 9f / 16f).toInt()

            val encoderSettings = VideoEncoderSettings.Builder()
                .setBitrate(
                    when (resolution) {
                        ExportResolution.RES_480P -> 2_000_000
                        ExportResolution.RES_720P -> 5_000_000
                        ExportResolution.RES_1080P -> 10_000_000
                        ExportResolution.RES_2K -> 16_000_000
                        ExportResolution.RES_4K -> 35_000_000
                    }
                )
                .build()

            val encoderFactory = DefaultEncoderFactory.Builder(context)
                .setRequestedVideoEncoderSettings(encoderSettings)
                .build()

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(
                    object : Transformer.Listener {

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
                            callback.onError(
                                exportException.message
                                    ?: "Video export failed."
                            )
                        }
                    }
                )
                .build()

            transformer.start(
                sequence,
                outputFile.absolutePath
            )

            callback.onProgress(5)

        } catch (e: Exception) {
            callback.onError(
                e.message ?: "Export start nahi ho paya."
            )
        }
    }
}
