package com.djgyansingh.videomasterai.audio

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class WaveformData(
    val sourceUri: String,
    val sampleCount: Int,
    val amplitudes: List<Float>
)

class AudioWaveformExtractor(
    private val context: Context
) {

    suspend fun extractWaveform(
        uriString: String,
        sampleCount: Int = 120
    ): WaveformData = withContext(Dispatchers.IO) {
        val safeSamples = sampleCount.coerceIn(16, 2_000)
        if (uriString.isBlank()) {
            return@withContext WaveformData(
                sourceUri = uriString,
                sampleCount = safeSamples,
                amplitudes = List(safeSamples) { 0.08f }
            )
        }

        val extractor = MediaExtractor()
        val rawPeaks = mutableListOf<Float>()

        try {
            extractor.setDataSource(context.applicationContext, Uri.parse(uriString), null)
            val audioTrackIndex = findAudioTrackIndex(extractor)
            if (audioTrackIndex < 0) {
                return@withContext fallbackWaveform(uriString, safeSamples)
            }

            extractor.selectTrack(audioTrackIndex)
            val buffer = ByteBuffer.allocate(64 * 1024)

            while (true) {
                buffer.clear()
                val bytesRead = extractor.readSampleData(buffer, 0)
                if (bytesRead <= 0) break

                val peak = estimateBufferPeak(buffer, bytesRead)
                rawPeaks.add(peak)
                extractor.advance()
            }
        } catch (_: Exception) {
            return@withContext fallbackWaveform(uriString, safeSamples)
        } finally {
            runCatching { extractor.release() }
        }

        if (rawPeaks.isEmpty()) {
            return@withContext fallbackWaveform(uriString, safeSamples)
        }

        val resampled = resamplePeaks(rawPeaks, safeSamples)
        WaveformData(
            sourceUri = uriString,
            sampleCount = safeSamples,
            amplitudes = resampled
        )
    }

    private fun findAudioTrackIndex(extractor: MediaExtractor): Int {
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (mime.startsWith("audio/")) {
                return i
            }
        }
        return -1
    }

    private fun estimateBufferPeak(buffer: ByteBuffer, size: Int): Float {
        var maxNorm = 0f
        var i = 0
        while (i + 1 < size) {
            val low = buffer.get(i).toInt() and 0xFF
            val high = buffer.get(i + 1).toInt()
            val sample = ((high shl 8) or low).toShort().toInt()
            val norm = min(1f, abs(sample) / 32768f)
            if (norm > maxNorm) {
                maxNorm = norm
            }
            i += 2
        }
        return max(0.05f, maxNorm)
    }

    private fun resamplePeaks(peaks: List<Float>, targetCount: Int): List<Float> {
        if (peaks.size == targetCount) return peaks
        val result = ArrayList<Float>(targetCount)
        val step = peaks.size.toFloat() / targetCount.toFloat()

        for (i in 0 until targetCount) {
            val start = (i * step).toInt().coerceIn(0, peaks.lastIndex)
            val end = ((i + 1) * step).toInt().coerceIn(start + 1, peaks.size)
            var bucketMax = 0f
            for (j in start until end) {
                if (peaks[j] > bucketMax) {
                    bucketMax = peaks[j]
                }
            }
            result.add(bucketMax.coerceIn(0.05f, 1.0f))
        }
        return result
    }

    private fun fallbackWaveform(uriString: String, sampleCount: Int): WaveformData {
        val hash = abs(uriString.hashCode())
        val list = List(sampleCount) { idx ->
            val wave = kotlin.math.sin((idx + (hash % 17)) * 0.35).toFloat()
            (0.25f + 0.55f * kotlin.math.abs(wave)).coerceIn(0.08f, 0.95f)
        }
        return WaveformData(
            sourceUri = uriString,
            sampleCount = sampleCount,
            amplitudes = list
        )
    }
}
