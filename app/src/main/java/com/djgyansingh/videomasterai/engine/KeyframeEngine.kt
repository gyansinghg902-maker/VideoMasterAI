
package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.AnimatableProperty
import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.InterpolationType
import com.djgyansingh.videomasterai.model.Keyframe
import com.djgyansingh.videomasterai.model.TimelineState
import java.util.UUID
import kotlin.math.abs

class KeyframeEngine {

    fun upsertKeyframe(
        state: TimelineState,
        clipId: String,
        property: AnimatableProperty,
        timeOffsetMs: Long,
        value: Float,
        interpolation: InterpolationType = InterpolationType.EASE_IN_OUT,
        snapToleranceMs: Long = 35L
    ): TimelineState {

        if (!value.isFinite()) return state

        val updatedTracks = state.tracks.map { track ->

            if (track.isLocked) return@map track

            track.copy(
                clips = track.clips.map clipLoop@{ clip ->

                    if (clip.id != clipId) return@clipLoop clip

                    val clampedOffset = timeOffsetMs.coerceIn(
                        0L,
                        clip.durationMs.coerceAtLeast(0L)
                    )

                    val tolerance = snapToleranceMs.coerceAtLeast(0L)

                    val existing = clip.keyframes.firstOrNull {
                        it.property == property &&
                            abs(it.timeOffsetMs - clampedOffset) <= tolerance
                    }

                    val updated = if (existing != null) {

                        clip.keyframes.map { keyframe ->
                            if (keyframe.id == existing.id) {
                                keyframe.copy(
                                    timeOffsetMs = clampedOffset,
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
                            timeOffsetMs = clampedOffset,
                            value = value,
                            interpolation = interpolation
                        )
                    }

                    clip.copy(
                        keyframes = updated.sortedBy {
                            it.timeOffsetMs
                        }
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

    fun keyframesForProperty(
        clip: Clip,
        property: AnimatableProperty
    ): List<Keyframe> {

        return clip.keyframes
            .filter {
                it.property == property && it.value.isFinite()
            }
            .sortedBy {
                it.timeOffsetMs
            }
    }

    fun evaluateValue(
        clip: Clip,
        property: AnimatableProperty,
        clipLocalTimeMs: Long,
        defaultValue: Float
    ): Float {

        if (!defaultValue.isFinite()) return 0f

        val frames = keyframesForProperty(clip, property)

        if (frames.isEmpty()) return defaultValue

        val time = clipLocalTimeMs.coerceAtLeast(0L)

        if (time <= frames.first().timeOffsetMs) {
            return frames.first().value
        }

        if (time >= frames.last().timeOffsetMs) {
            return frames.last().value
        }

        for (i in 0 until frames.size - 1) {

            val previous = frames[i]
            val next = frames[i + 1]

            if (time >= previous.timeOffsetMs &&
                time <= next.timeOffsetMs
            ) {

                val span = (
                    next.timeOffsetMs - previous.timeOffsetMs
                ).coerceAtLeast(1L)

                val rawT = (
                    (time - previous.timeOffsetMs).toFloat() /
                        span.toFloat()
                ).coerceIn(0f, 1f)

                val easedT = applyEasing(
                    rawT,
                    previous.interpolation
                )

                return previous.value +
                    (next.value - previous.value) * easedT
            }
        }

        return defaultValue
    }

    private fun applyEasing(
        t: Float,
        type: InterpolationType
    ): Float {

        val safeT = t.coerceIn(0f, 1f)

        return when (type) {

            InterpolationType.LINEAR -> safeT

            InterpolationType.EASE_IN ->
                safeT * safeT

            InterpolationType.EASE_OUT ->
                1f - (1f - safeT) * (1f - safeT)

            InterpolationType.EASE_IN_OUT ->
                if (safeT < 0.5f) {
                    2f * safeT * safeT
                } else {
                    1f - ((-2f * safeT + 2f).let {
                        it * it
                    }) / 2f
                }
        }
    }
}
