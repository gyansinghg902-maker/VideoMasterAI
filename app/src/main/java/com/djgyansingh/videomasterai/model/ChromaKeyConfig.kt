
package com.djgyansingh.videomasterai.model

import android.graphics.Color

data class ChromaKeyConfig(
    val enabled: Boolean = false,
    val keyColorArgb: Int = Color.GREEN,
    val similarity: Float = 0.3f,
    val smoothness: Float = 0.1f,
    val spillSuppression: Float = 0.5f
) {
    val isValid: Boolean
        get() = similarity.isFinite() &&
            smoothness.isFinite() &&
            spillSuppression.isFinite() &&
            similarity in 0f..1f &&
            smoothness in 0f..1f &&
            spillSuppression in 0f..1f
}
