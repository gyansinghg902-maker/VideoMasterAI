
package com.djgyansingh.videomasterai.ui

import android.net.Uri

data class ProjectDraft(
    val id: String,
    val title: String,
    val videoUri: Uri,
    val durationText: String,
    val lastEdited: String
)
