fun trimClip(
    clips: List<TimelineClip>,
    clipId: String,
    newStartMs: Long,
    newEndMs: Long
): List<TimelineClip> {

    val safeStart = newStartMs.coerceAtLeast(0L)
    val safeEnd = newEndMs.coerceAtLeast(0L)

    if (safeEnd <= safeStart + 200L) return clips

    return clips.map { clip ->
        if (clip.id == clipId) {
            clip.copy(
                startMs = safeStart,
                endMs = safeEnd
            )
        } else {
            clip
        }
    }
}
