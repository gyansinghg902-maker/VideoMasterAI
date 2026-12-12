package com.djgyansingh.videomasterai.engine

import android.net.Uri
import java.util.UUID

data class EditableClipItem(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val startMs: Long,
    val endMs: Long,
    val speed: Float = 1.0f,
    val isReversed: Boolean = false
) {
    val durationMs: Long
        get() = ((endMs - startMs).coerceAtLeast(100L) / speed.coerceIn(0.25f, 4.0f)).toLong()
}

object ClipActionsEngine {

    // चुनी हुई क्लिप को ठीक उसके आगे डुप्लीकेट करना
    fun duplicateClip(
        clips: List<EditableClipItem>,
        clipId: String?
    ): Pair<List<EditableClipItem>, String?> {
        if (clips.isEmpty() || clipId == null) return clips to clipId
        val index = clips.indexOfFirst { it.id == clipId }
        if (index == -1) return clips to clipId

        val original = clips[index]
        val copy = original.copy(id = UUID.randomUUID().toString())
        val updated = clips.toMutableList().apply {
            add(index + 1, copy)
        }
        return updated to copy.id
    }

    // चुनी हुई क्लिप का Reverse स्टेट टॉगल करना
    fun toggleReverse(
        clips: List<EditableClipItem>,
        clipId: String?
    ): List<EditableClipItem> {
        if (clips.isEmpty() || clipId == null) return clips
        return clips.map { clip ->
            if (clip.id == clipId) clip.copy(isReversed = !clip.isReversed) else clip
        }
    }
}
