package com.djgyansingh.videomasterai.export

import androidx.media3.common.MimeTypes
import com.djgyansingh.videomasterai.model.ExportConfig
import com.djgyansingh.videomasterai.model.ExportPreset
import com.djgyansingh.videomasterai.model.ExportQuality
import com.djgyansingh.videomasterai.model.ExportResolution
import kotlin.math.max

class ExportPresetManager {

    fun configForPreset(preset: ExportPreset): ExportConfig {
        return when (preset) {
            ExportPreset.REELS_1080P_60 -> ExportConfig(
                preset = ExportPreset.REELS_1080P_60,
                resolution = ExportResolution.RES_1080P,
                fps = 60,
                bitrateMbps = 18,
                containerMimeType = MimeTypes.VIDEO_MP4,
                includeAudio = true
            )
            ExportPreset.YOUTUBE_4K_60 -> ExportConfig(
                preset = ExportPreset.YOUTUBE_4K_60,
                resolution = ExportResolution.RES_4K,
                fps = 60,
                bitrateMbps = 45,
                containerMimeType = MimeTypes.VIDEO_MP4,
                includeAudio = true
            )
            ExportPreset.WHATSAPP_FAST_720P -> ExportConfig(
                preset = ExportPreset.WHATSAPP_FAST_720P,
                resolution = ExportResolution.RES_720P,
                fps = 30,
                bitrateMbps = 6,
                containerMimeType = MimeTypes.VIDEO_MP4,
                includeAudio = true
            )
            ExportPreset.CUSTOM -> ExportConfig(
                preset = ExportPreset.CUSTOM,
                resolution = ExportResolution.RES_1080P,
                fps = 30,
                bitrateMbps = 14,
                containerMimeType = MimeTypes.VIDEO_MP4,
                includeAudio = true
            )
        }
    }

    fun normalizeConfig(config: ExportConfig): ExportConfig {
        val safeFps = config.fps.coerceIn(24, 60)
        val safeBitrate = config.bitrateMbps.coerceIn(2, 50)
        val safeMime = config.containerMimeType.ifBlank { MimeTypes.VIDEO_MP4 }
        return config.copy(
            fps = safeFps,
            bitrateMbps = safeBitrate,
            containerMimeType = safeMime
        )
    }

    fun estimateOutputSizeBytes(
        config: ExportConfig,
        durationMs: Long
    ): Long {
        val normalized = normalizeConfig(config)
        val safeDurationSec = max(0L, durationMs) / 1000.0
        val videoBitsPerSec = normalized.bitrateMbps * 1_000_000.0
        val audioBitsPerSec = if (normalized.includeAudio) 192_000.0 else 0.0
        val totalBytes = ((videoBitsPerSec + audioBitsPerSec) * safeDurationSec) / 8.0
        return max(0L, totalBytes.toLong())
    }

    fun qualityLabel(config: ExportConfig): ExportQuality {
        val normalized = normalizeConfig(config)
        return when {
            normalized.resolution == ExportResolution.RES_4K && normalized.fps >= 60 -> ExportQuality.ULTRA
            normalized.resolution == ExportResolution.RES_1080P && normalized.fps >= 60 -> ExportQuality.HIGH
            normalized.resolution == ExportResolution.RES_1080P -> ExportQuality.BALANCED
            else -> ExportQuality.COMPACT
        }
    }
}
