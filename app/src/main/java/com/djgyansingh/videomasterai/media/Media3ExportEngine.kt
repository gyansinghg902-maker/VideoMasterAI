package com.djgyansingh.videomasterai.media

import android.content.Context
import android.os.Environment
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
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

            if (!outputDir.exists() && !outputDir.mkdirs()) {
                callback.onError("Output folder nahi ban paya.")
                return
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
                            .setStartPositionMs(
                                clip.trimStartMs.coerceAtLeast(0L)
                            )
                            .setEndPositionMs(clip.trimEndMs)
                            .build()
                    )
                    .build()

                val isMuted = clip.volume <= 0f

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(isMuted)
                    .build()
            }

            val sequence = EditedMediaItemSequence.Builder(
                editedItems
            ).build()

            val composition = Composition.Builder(
                listOf(sequence)
            ).build()

            val height = when (resolution.name) {
                "SD_480", "RES_480P" -> 480
                "HD_720", "RES_720P" -> 720
                "FHD_1080", "RES_1080P" -> 1080
                "QHD_1440", "RES_2K" -> 1440
                "UHD_4K", "RES_4K" -> 2160
                "ORIGINAL" -> 1080
                else -> 1080
            }

            val bitrate = when (height) {
                480 -> 2_500_000
                720 -> 5_000_000
                1080 -> 10_000_000
                1440 -> 16_000_000
                2160 -> 25_000_000
                else -> 10_000_000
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
                            outputFile.delete()
                            callback.onError(
                                exportException.message
                                    ?: "Video export failed."
                            )
                        }
                    }
                )
                .build()

            transformer.start(
                composition,
                outputFile.absolutePath
            )

            callback.onProgress(5)

        } catch (e: Exception) {
            callback.onError(
                e.localizedMessage ?: "Export start nahi ho paya."
            )
        }
    }
}
