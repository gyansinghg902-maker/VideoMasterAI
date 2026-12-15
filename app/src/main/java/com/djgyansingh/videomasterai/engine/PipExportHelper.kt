
package com.djgyansingh.videomasterai.engine

import android.net.Uri

import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence

import com.djgyansingh.videomasterai.ui.PipLayerState

object PipExportHelper {

    @OptIn(UnstableApi::class)
    fun appendPipSequenceIfPresent(
        sequences: MutableList<EditedMediaItemSequence>,
        pipState: PipLayerState,
        totalVideoDurationMs: Long
    ) {
        val pipUri = pipState.pipUri ?: return

        val durationMs = totalVideoDurationMs.coerceAtLeast(1000L)

        val pipMediaItem = MediaItem.Builder()
            .setUri(pipUri)
            .setClippingConfiguration(
                MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(0L)
                    .setEndPositionMs(durationMs)
                    .build()
            )
            .build()

        val pipEditedItem = EditedMediaItem.Builder(pipMediaItem)
            .build()

        sequences.add(
            EditedMediaItemSequence(listOf(pipEditedItem))
        )
    }

    @OptIn(UnstableApi::class)
    fun buildFinalComposition(
        mainVideoItems: List<EditedMediaItem>,
        musicUri: Uri?,
        pipState: PipLayerState,
        totalVideoDurationMs: Long
    ): Composition {

        require(mainVideoItems.isNotEmpty()) {
            "Main video sequence is empty"
        }

        val sequences = mutableListOf<EditedMediaItemSequence>()

        // Main video sequence
        sequences.add(
            EditedMediaItemSequence(mainVideoItems)
        )

        // Background music sequence
        if (musicUri != null) {

            val durationMs = totalVideoDurationMs.coerceAtLeast(1000L)

            val musicMediaItem = MediaItem.Builder()
                .setUri(musicUri)
                .setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(0L)
                        .setEndPositionMs(durationMs)
                        .build()
                )
                .build()

            val musicEditedItem = EditedMediaItem.Builder(musicMediaItem)
                .setRemoveVideo(true)
                .build()

            sequences.add(
                EditedMediaItemSequence(listOf(musicEditedItem))
            )
        }

        // PIP sequence
        appendPipSequenceIfPresent(
            sequences = sequences,
            pipState = pipState,
            totalVideoDurationMs = totalVideoDurationMs
        )

        return Composition.Builder(sequences).build()
    }
}
