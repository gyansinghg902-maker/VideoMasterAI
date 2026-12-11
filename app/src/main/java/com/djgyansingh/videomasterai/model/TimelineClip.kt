
package com.djgyansingh.videomasterai.model

import android.net.Uri

data class TimelineClip(
    val id: String = java.util.UUID.randomUUID().toString(),
    val uri: Uri,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = 0L,
    val muted: Boolean = false
)
