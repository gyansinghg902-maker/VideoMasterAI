package com.djgyansingh.videomasterai.engine

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object ThumbnailExtractor {

    suspend fun extractFrames(
        context: Context,
        videoUri: Uri,
        count: Int = 8
    ): List<Bitmap> = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, videoUri)
            val durationMs = retriever.extractMetadata(
                MediaMetadataRetriever.METADATA_KEY_DURATION
            )?.toLongOrNull() ?: return@withContext emptyList()

            if (durationMs <= 0L) return@withContext emptyList()

            val frames = mutableListOf<Bitmap>()
            val stepUs = (durationMs * 1000L) / count.coerceAtLeast(1)

            for (i in 0 until count) {
                val timeUs = (i * stepUs).coerceAtMost((durationMs - 100L).coerceAtLeast(0L) * 1000L)
                val rawBitmap = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (rawBitmap != null) {
                    val scaled = Bitmap.createScaledBitmap(rawBitmap, 120, 120, true)
                    if (scaled != rawBitmap) rawBitmap.recycle()
                    frames.add(scaled)
                }
            }
            frames
        } catch (_: Exception) {
            emptyList()
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }
}
