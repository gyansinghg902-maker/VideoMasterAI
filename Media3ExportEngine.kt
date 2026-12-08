
package com.djgyansingh.videomasterai.media

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Contrast
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.HslAdjustment
import androidx.media3.effect.Presentation
import androidx.media3.effect.RgbAdjustment
import androidx.media3.effect.RgbFilter
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.djgyansingh.videomasterai.model.*
import java.io.File

object Media3ExportEngine {

    @OptIn(UnstableApi::class)
    fun exportProject(
        context: Context,
        clips: List<TimelineClip>,
        ratio: AspectRatio,
        resolution: ExportResolution,
        fps: ExportFps,
        bitrateMbps: Int,
        outputFile: File,
        onCompleted: (File) -> Unit,
        onError: (Throwable) -> Unit
    ) {

        if (clips.isEmpty()) {
            onError(
                IllegalStateException(
                    "Export karne ke liye video clip add karein."
                )
            )
            return
        }

        try {

            outputFile.parentFile?.mkdirs()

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

                val videoEffects = mutableListOf<Effect>()

                // Rotation, Zoom aur Flip
                if (
                    clip.rotationDeg != 0 ||
                    clip.fineRotationDeg != 0f ||
                    clip.cropZoom != 1.0f ||
                    clip.flipH ||
                    clip.flipV
                ) {
                    val sx = clip.cropZoom *
                        (if (clip.flipH) -1f else 1f)

                    val sy = clip.cropZoom *
                        (if (clip.flipV) -1f else 1f)

                    videoEffects.add(
                        ScaleAndRotateTransformation.Builder()
                            .setRotationDegrees(
                                -(clip.rotationDeg +
                                    clip.fineRotationDeg)
                            )
                            .setScale(sx, sy)
                            .build()
                    )
                }

                // Contrast
                if (clip.contrast != 0f) {
                    videoEffects.add(
                        Contrast(
                            clip.contrast.coerceIn(-1f, 1f)
                        )
                    )
                }

                // Color Grading
                if (
                    clip.hueShift != 0f ||
                    clip.saturation != 0f ||
                    clip.brightness != 0f ||
                    clip.exposure != 0f
                ) {
                    videoEffects.add(
                        HslAdjustment.Builder()
                            .adjustHue(clip.hueShift)
                            .adjustSaturation(
                                clip.saturation * 100f
                            )
                            .adjustLightness(
                                (clip.brightness +
                                    clip.exposure) * 50f
                            )
                            .build()
                    )
                }

                // Warmth
                if (
                    clip.warmth > 0f ||
                    clip.lutId == "bollywood-gold"
                ) {
                    val warmth = clip.warmth.coerceAtLeast(
                        if (clip.lutId == "bollywood-gold") {
                            0.25f
                        } else {
                            0f
                        }
                    )

                    videoEffects.add(
                        RgbAdjustment.Builder()
                            .setRedScale(1f + warmth * 0.35f)
                            .setBlueScale(
                                (1f - warmth * 0.25f)
                                    .coerceAtLeast(0.5f)
                            )
                            .build()
                    )
                }

                // Black and White
                if (clip.filterId == "bw-cinema") {
                    videoEffects.add(
                        RgbFilter.createGrayscaleFilter()
                    )
                }

                // FPS
                videoEffects.add(
                    FrameDropEffect.createDefaultFrameDropEffect(
                        fps.fps.toFloat()
                    )
                )

                // Aspect Ratio and Resolution
                val rawWidth = if (ratio.h > ratio.w) {
                    resolution.shortSide
                } else {
                    resolution.shortSide * ratio.w / ratio.h
                }

                val rawHeight = if (ratio.h > ratio.w) {
                    resolution.shortSide * ratio.h / ratio.w
                } else {
                    resolution.shortSide
                }

                val targetWidth = ((rawWidth + 1) / 2) * 2
                val targetHeight = ((rawHeight + 1) / 2) * 2

                videoEffects.add(
                    Presentation.createForWidthAndHeight(
                        targetWidth,
                        targetHeight,
                        Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP
                    )
                )

                val audioProcessors =
                    emptyList<AudioProcessor>()

                EditedMediaItem.Builder(mediaItem)
                    .setRemoveAudio(clip.muted)
                    .setEffects(
                        Effects(
                            audioProcessors,
                            videoEffects
                        )
                    )
                    .build()
            }

            // Create Timeline Sequence
            val sequence =
                EditedMediaItemSequence.Builder(editedItems)
                    .build()

            // Create Composition ONLY ONCE
            val composition =
                Composition.Builder(listOf(sequence))
                    .build()

            // Video Encoder
            val encoderFactory =
                DefaultEncoderFactory.Builder(context)
                    .setRequestedVideoEncoderSettings(
                        VideoEncoderSettings.Builder()
                            .setBitrate(
                                bitrateMbps.coerceIn(1, 50) *
                                    1_000_000
                            )
                            .build()
                    )
                    .build()

            // Transformer
            val transformer =
                Transformer.Builder(context)
                    .setVideoMimeType(MimeTypes.VIDEO_H264)
                    .setAudioMimeType(MimeTypes.AUDIO_AAC)
                    .setEncoderFactory(encoderFactory)
                    .addListener(
                        object : Transformer.Listener {

                            override fun onCompleted(
                                composition: Composition,
                                exportResult: ExportResult
                            ) {
                                onCompleted(outputFile)
                            }

                            override fun onError(
                                composition: Composition,
                                exportResult: ExportResult,
                                exportException: ExportException
                            ) {
                                onError(exportException)
                            }
                        }
                    )
                    .build()

            // Start Export
            transformer.start(
                composition,
                outputFile.absolutePath
            )

        } catch (e: Exception) {
            onError(e)
        }
    }
}
