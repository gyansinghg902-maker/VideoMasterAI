
package com.djgyansingh.videomasterai.model

enum class TransitionType(
    val defaultDurationMs: Long
) {
    CUT(0L),
    FADE(400L),
    DISSOLVE(400L),
    ZOOM_IN(350L),
    ZOOM_OUT(350L),
    SLIDE_LEFT(300L),
    SLIDE_RIGHT(300L),
    SLIDE_UP(300L),
    SLIDE_DOWN(300L),
    WIPE_LEFT(300L),
    WIPE_RIGHT(300L),
    FLASH(250L),
    GLITCH(250L)
}
