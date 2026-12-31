package com.djgyansingh.videomasterai.model

/**
 * Persistable transition configuration for a boundary between two timeline clips.
 * Rendering is intentionally handled by the export pipeline, not by this model.
 */
enum class VideoTransitionType(val displayName: String) {
    NONE("None"),
    FADE("Fade"),
    DISSOLVE("Dissolve"),
    WIPE_LEFT("Wipe Left"),
    WIPE_RIGHT("Wipe Right"),
    WIPE_UP("Wipe Up"),
    WIPE_DOWN("Wipe Down"),
    ZOOM_IN("Zoom In"),
    ZOOM_OUT("Zoom Out"),
    FLASH_WHITE("Flash White"),
    BLUR("Blur")
}

data class TransitionSettings(
    val type: VideoTransitionType = VideoTransitionType.FADE,
    /** Duration in milliseconds. Kept in a bounded range for editor stability. */
    val durationMs: Long = 600L,
    /** Optional easing curve identifier understood by the renderer. */
    val easing: TransitionEasing = TransitionEasing.EASE_IN_OUT
) {
    init {
        require(durationMs in MIN_DURATION_MS..MAX_DURATION_MS) {
            "Transition duration must be between $MIN_DURATION_MS and $MAX_DURATION_MS ms."
        }
    }

    companion object {
        const val MIN_DURATION_MS = 100L
        const val MAX_DURATION_MS = 3_000L
    }
}

enum class TransitionEasing {
    LINEAR,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT
}

/** Stable key for storing one transition at a timeline clip boundary. */
data class ClipBoundaryTransition(
    val fromClipId: String,
    val toClipId: String,
    val settings: TransitionSettings
) {
    init {
        require(fromClipId.isNotBlank()) { "fromClipId cannot be blank." }
        require(toClipId.isNotBlank()) { "toClipId cannot be blank." }
        require(fromClipId != toClipId) { "A transition needs two different clips." }
    }
}
