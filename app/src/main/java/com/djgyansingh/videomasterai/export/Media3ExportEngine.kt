
package com.djgyansingh.videomasterai.export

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
            val moviesDir = context.getExternalFilesDir(
                Environment.DIRECTORY_MOVIES
            ) ?: context.filesDir

            val outputDir = File(moviesDir, "VideoMasterAI")

            if (!outputDir.exists() && !outputDir.mkdirs()) {
                callback.onError("Output folder nahi ban paya.")
                return
            }

            val outputFile = File(
                outputDir,
                "VMAI_${System.currentTimeMillis()}.mp4"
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

                val mediaItem = mediaBuilder.build()

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(clip.isMuted || clip.volume <= 0f)
                    .build()
            }

            val sequence = EditedMediaItemSequence.Builder(
                editedItems
            ).build()

            val composition = Composition.Builder(
                listOf(sequence)
            ).build()

            val bitrate = when (resolution) {
                ExportResolution.HD_720 -> 5_000_000
                ExportResolution.FHD_1080 -> 10_000_000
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
