
package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.AnimatableProperty
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.InterpolationType
import com.djgyansingh.videomasterai.model.Keyframe
import com.djgyansingh.videomasterai.model.TimelineState
import java.util.UUID

class KeyframeEngine {

    fun upsertKeyframe(
        state: TimelineState,
        clipId: String,
        property: AnimatableProperty,
        timeOffsetMs: Long,
        value: Float,
        interpolation: InterpolationType =
            InterpolationType.EASE_IN_OUT,
        snapToleranceMs: Long = 35L
    ): TimelineState {

        if (!value.isFinite()) return state

        val updatedTracks = state.tracks.map { track ->

            if (track.isLocked) return@map track

            track.copy(
                clips = track.clips.map { clip ->

                    if (clip.id != clipId) return@map clip

                    val safeDuration = clip.durationMs.coerceAtLeast(0L)

                    val safeTime = timeOffsetMs.coerceIn(
                        0L,
                        safeDuration
                    )

                    val tolerance = snapToleranceMs.coerceAtLeast(0L)

                    val existing = clip.keyframes.firstOrNull {
                        it.property == property &&
                            kotlin.math.abs(
                                it.timeOffsetMs - safeTime
                            ) <= tolerance
                    }

                    val updated = if (existing != null) {
                        clip.keyframes.map { keyframe ->
                            if (keyframe.id == existing.id) {
                                keyframe.copy(
                                    timeOffsetMs = safeTime,
                                    value = value,
                                    interpolation = interpolation
                                )
                            } else {
                                keyframe
                            }
                        }
                    } else {
                        clip.keyframes + Keyframe(
                            id = UUID.randomUUID().toString(),
                            property = property,
                            timeOffsetMs = safeTime,
                            value = value,
                            interpolation = interpolation
                        )
                    }

                    clip.copy(
                        keyframes = updated.sortedWith(
                            compareBy<Keyframe> {
                                it.timeOffsetMs
                            }.thenBy {
                                it.id
                            }
                        )
                    )
                }
            )
        }

        return state.copy(tracks = updatedTracks)
    }

    fun removeKeyframe(
        state: TimelineState,
        clipId: String,
        keyframeId: String
    ): TimelineState {

        val updatedTracks = state.tracks.map { track ->

            if (track.isLocked) return@map track

            track.copy(
                clips = track.clips.map { clip ->

                    if (clip.id != clipId) {
                        clip
                    } else {
                        clip.copy(
                            keyframes = clip.keyframes.filterNot {
                                it.id == keyframeId
                            }
                        )
                    }
                }
            )
        }

        return state.copy(tracks = updatedTracks)
    }

    fun clearKeyframesForProperty(
        state: TimelineState,
        clipId: String,
        property: AnimatableProperty
    ): TimelineState {

        val updatedTracks = state.tracks.map { track ->

            if (track.isLocked) return@map track

            track.copy(
                clips = track.clips.map { clip ->

                    if (clip.id != clipId) {
                        clip
                    } else {
                        clip.copy(
                            keyframes = clip.keyframes.filterNot {
                                it.property == property
                            }
                        )
                    }
                }
            )
        }

        return state.copy(tracks = updatedTracks)
    }

    fun clearAllKeyframes(
        state: TimelineState,
        clipId: String
    ): TimelineState {

        val updatedTracks = state.tracks.map { track ->

            if (track.isLocked) return@map track

            track.copy(
                clips = track.clips.map { clip ->

                    if (clip.id == clipId) {
                        clip.copy(keyframes = emptyList())
                    } else {
                        clip
                    }
                }
            )
        }

        return state.copy(tracks = updatedTracks)
    }

    fun keyframesForProperty(
        clip: Clip,
        property: AnimatableProperty
    ): List<Keyframe> {

        return clip.keyframes
            .filter { it.property == property }
            .sortedBy { it.timeOffsetMs }
    }

    fun evaluateValue(
        clip: Clip,
        property: AnimatableProperty,
        clipLocalTimeMs: Long,
        defaultValue: Float
    ): Float {

        val frames = keyframesForProperty(clip, property)

        if (frames.isEmpty()) return defaultValue

        val safeTime = clipLocalTimeMs.coerceAtLeast(0L)

        if (safeTime <= frames.first().timeOffsetMs) {
            return frames.first().value
        }

        if (safeTime >= frames.last().timeOffsetMs) {
            return frames.last().value
        }

        for (i in 0 until frames.size - 1) {

            val previous = frames[i]
            val next = frames[i + 1]

            if (safeTime >= previous.timeOffsetMs &&
                safeTime <= next.timeOffsetMs
            ) {

                val span = (
                    next.timeOffsetMs - previous.timeOffsetMs
                ).coerceAtLeast(1L)

                val progress = (
                    (safeTime - previous.timeOffsetMs).toFloat() /
                        span.toFloat()
                    ).coerceIn(0f, 1f)

                val eased = applyEasing(
                    progress,
                    previous.interpolation
                )

                return previous.value +
                    (next.value - previous.value) * eased
            }
        }

        return frames.last().value
    }

    fun applyEasing(
        t: Float,
        type: InterpolationType
    ): Float {

        val value = t.coerceIn(0f, 1f)

        return when (type) {

            InterpolationType.LINEAR -> value

            InterpolationType.EASE_IN ->
                value * value

            InterpolationType.EASE_OUT ->
                1f - (1f - value) * (1f - value)

            InterpolationType.EASE_IN_OUT -> {
                if (value < 0.5f) {
                    2f * value * value
                } else {
                    1f - (
                        (-2f * value + 2f) *
                            (-2f * value + 2f)
                        ) / 2f
                }
            }
        }
    }
}
