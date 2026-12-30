@file:OptIn(androidx.media3.common.util.UnstableApi::class)

package com.djgyansingh.videomasterai.media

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
import java.io.File

/** Real single-source video transcode used by Compressor and Converter screens.
 * Output is MP4/H.264 + AAC. Android Media3 does not provide arbitrary MKV/WEBM
 * muxing on every device, so this processor deliberately advertises MP4 only.
 */
object FeatureMediaProcessor {
    data class Config(
        val width: Int = 1280,
        val height: Int = 720,
        val videoBitrate: Int = 5_000_000,
        val keepAudio: Boolean = true
    )

    interface Callback {
        fun onProgress(percent: Int)
        fun onCompleted(file: File)
        fun onError(message: String)
    }

    @Volatile private var active: Transformer? = null

    @Synchronized
    fun cancel() {
        runCatching { active?.cancel() }
        active = null
    }

    @Synchronized
    fun transcode(context: Context, source: Uri, config: Config, callback: Callback) {
        cancel()
        if (source == Uri.EMPTY || source.toString().isBlank()) {
            callback.onError("पहले एक वैध वीडियो चुनें।")
            return
        }
        val safeWidth = config.width.coerceIn(320, 3840)
        val safeHeight = config.height.coerceIn(320, 3840)
        val safeBitrate = config.videoBitrate.coerceIn(500_000, 40_000_000)
        val app = context.applicationContext
        val dir = File(app.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: app.filesDir, "VideoMasterAI")
        if (!dir.exists() && !dir.mkdirs()) {
            callback.onError("Output folder नहीं बन पाया।")
            return
        }
        val output = File(dir, "VMAI_${System.currentTimeMillis()}.mp4")
        try {
            val presentation = Presentation.createForWidthAndHeight(
                safeWidth, safeHeight, Presentation.LAYOUT_SCALE_TO_FIT
            )
            val edited = EditedMediaItem.Builder(MediaItem.fromUri(source))
                .setRemoveAudio(!config.keepAudio)
                .setEffects(Effects(emptyList(), listOf(presentation)))
                .build()
            val composition = Composition.Builder(
                listOf(EditedMediaItemSequence.Builder(listOf(edited)).build())
            ).build()
            val encoderSettings = VideoEncoderSettings.Builder()
                .setBitrate(safeBitrate)
                .build()
            val encoderFactory = DefaultEncoderFactory.Builder(app)
                .setRequestedVideoEncoderSettings(encoderSettings)
                .build()
            val transformer = Transformer.Builder(app)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                        active = null
                        if (output.exists() && output.length() > 0L) {
                            callback.onProgress(100)
                            callback.onCompleted(output)
                        } else callback.onError("Export file नहीं बनी।")
                    }

                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) {
                        active = null
                        output.delete()
                        callback.onError(exportException.localizedMessage ?: "Video processing विफल हुआ।")
                    }
                })
                .build()
            active = transformer
            callback.onProgress(1)
            transformer.start(composition, output.absolutePath)
        } catch (error: Exception) {
            active = null
            output.delete()
            callback.onError(error.localizedMessage ?: "Video processing शुरू नहीं हो पाया।")
        }
    }
}
