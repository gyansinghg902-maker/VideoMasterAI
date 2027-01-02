
package com.djgyansingh.videomasterai.export

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.Effect
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.FrameDropEffect
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.VideoEncoderSettings
import com.djgyansingh.videomasterai.settings.ExportSettings

data class ResolvedExportConfig(
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateBps: Int,
    val hdrEnabled: Boolean,
    val audioSampleRateHz: Int,
    val audioBitrateBps: Int
)

@OptIn(UnstableApi::class)
object ExportConfigMapper {

    fun toResolvedConfig(
        settings: ExportSettings
    ): ResolvedExportConfig {

        return ResolvedExportConfig(
            width = settings.resolutionWidth.coerceIn(360, 7680),
            height = settings.resolutionHeight.coerceIn(360, 7680),
            fps = settings.fps.coerceIn(15, 60),
            bitrateBps = settings.bitrateMbps
                .coerceIn(1, 120) * 1_000_000,
            hdrEnabled = settings.hdrEnabled,
            audioSampleRateHz = settings.audioSampleRateHz
                .coerceIn(8000, 192000),
            audioBitrateBps = settings.audioBitrateKbps
                .coerceIn(64, 512) * 1000
        )
    }

    fun buildVideoEffects(
        config: ResolvedExportConfig
    ): Effects {

        val presentationEffect: Effect =
            Presentation.createForWidthAndHeight(
                config.width,
                config.height,
                Presentation.LAYOUT_SCALE_TO_FIT
            )

        val frameDropEffect: Effect =
            FrameDropEffect.createDefaultFrameDropEffect(
                config.fps.toFloat()
            )

        return Effects(
            emptyList(),
            listOf(
                presentationEffect,
                frameDropEffect
            )
        )
    }

    fun buildEncoderFactory(
        context: Context,
        config: ResolvedExportConfig
    ): DefaultEncoderFactory {

        val encoderSettings =
            VideoEncoderSettings.Builder()
                .setBitrate(config.bitrateBps)
                .build()

        return DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(encoderSettings)
            .build()
    }

    fun buildComposition(
        editedMediaItems: List<EditedMediaItem>,
        config: ResolvedExportConfig
    ): Composition {

        require(editedMediaItems.isNotEmpty()) {
            "Export requires at least one media item."
        }

        val hdrMode = if (config.hdrEnabled) {
            Composition.HDR_MODE_KEEP_HDR
        } else {
            Composition.HDR_MODE_TONE_MAP_HDR_TO_SDR_USING_OPEN_GL
        }

        val sequence = EditedMediaItemSequence.Builder(
            editedMediaItems
        ).build()

        return Composition.Builder(
            listOf(sequence)
        )
            .setHdrMode(hdrMode)
            .build()
    }
}
