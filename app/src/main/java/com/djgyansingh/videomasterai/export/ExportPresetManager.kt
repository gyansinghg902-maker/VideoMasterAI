
package com.djgyansingh.videomasterai.export

import androidx.media3.common.MimeTypes
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.ExportPreset
import com.djgyansingh.videomasterai.model.ExportQuality
import com.djgyansingh.videomasterai.model.ExportResolution
import com.djgyansingh.videomasterai.model.ExportFrameRate
import kotlin.math.max

class ExportPresetManager {

    fun configForPreset(preset: ExportPreset): ExportConfig {
        val resolution: ExportResolution
        val fps: Int
        val bitrate: Int

        when (preset) {
            ExportPreset.REELS_1080P_60 -> {
                resolution = ExportResolution.RES_1080P
                fps = 60
                bitrate = 18
            }

            ExportPreset.YOUTUBE_4K_60 -> {
                resolution = ExportResolution.RES_4K
                fps = 60
                bitrate = 45
            }

            ExportPreset.WHATSAPP_FAST_720P -> {
                resolution = ExportResolution.RES_720P
                fps = 30
                bitrate = 6
            }

            ExportPreset.CUSTOM -> {
                resolution = ExportResolution.RES_1080P
                fps = 30
                bitrate = 14
            }
        }

        return ExportConfig(
            preset = preset,
            resolution = resolution,
            frameRate = when (fps) {
                24 -> ExportFrameRate.FPS_24
                60 -> ExportFrameRate.FPS_60
                else -> ExportFrameRate.FPS_30
            },
            fps = fps,
            videoBitrateMbps = bitrate,
            bitrateMbps = bitrate,
            containerMimeType = MimeTypes.VIDEO_MP4,
            includeAudio = true
        )
    }

    fun normalizeConfig(config: ExportConfig): ExportConfig {
        val safeFps = config.fps.coerceIn(24, 60)
        val safeBitrate = config.bitrateMbps.coerceIn(2, 50)
        val safeMime = config.containerMimeType.ifBlank {
            MimeTypes.VIDEO_MP4
        }

        val frameRate = when {
            safeFps < 27 -> ExportFrameRate.FPS_24
            safeFps < 45 -> ExportFrameRate.FPS_30
            else -> ExportFrameRate.FPS_60
        }

        return config.copy(
            fps = safeFps,
            frameRate = frameRate,
            bitrateMbps = safeBitrate,
            videoBitrateMbps = safeBitrate,
            containerMimeType = safeMime
        )
    }

    fun estimateOutputSizeBytes(
        config: ExportConfig,
        durationMs: Long
    ): Long {
        val normalized = normalizeConfig(config)
        val durationSeconds = max(0L, durationMs) / 1000.0

        val videoBitsPerSecond =
            normalized.bitrateMbps * 1_000_000.0

        val audioBitsPerSecond =
            if (normalized.includeAudio) {
                normalized.audioBitrateKbps * 1000.0
            } else {
                0.0
            }

        val totalBytes =
            ((videoBitsPerSecond + audioBitsPerSecond) *
                    durationSeconds) / 8.0

        return max(0L, totalBytes.toLong())
    }

    fun qualityLabel(config: ExportConfig): ExportQuality {
        val normalized = normalizeConfig(config)

        return when {
            normalized.resolution == ExportResolution.RES_4K &&
                    normalized.fps >= 60 -> ExportQuality.ULTRA

            normalized.resolution == ExportResolution.RES_1080P &&
                    normalized.fps >= 60 -> ExportQuality.HIGH

            normalized.resolution == ExportResolution.RES_1080P ->
                ExportQuality.BALANCED

            else -> ExportQuality.COMPACT
        }
    }
}
