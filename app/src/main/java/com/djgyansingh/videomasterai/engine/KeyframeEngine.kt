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
        interpolation: InterpolationType = InterpolationType.EASE_IN_OUT,
        snapToleranceMs: Long = 35L
    ): TimelineState {
        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id != clipId) return@map clip

                    val clampedOffset = timeOffsetMs.coerceIn(0L, clip.durationMs.coerceAtLeast(0L))
                    val existingNear = clip.keyframes.firstOrNull {
                        it.property == property && kotlin.math.abs(it.timeOffsetMs - clampedOffset) <= snapToleranceMs
                    }

                    val updatedKeyframes = if (existingNear != null) {
                        clip.keyframes.map { kf ->
                            if (kf.id == existingNear.id) {
                                kf.copy(
                                    timeOffsetMs = clampedOffset,
                                    value = value,
                                    interpolation = interpolation
                                )
                            } else {
                                kf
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
                    }.sortedBy { it.timeOffsetMs }

                    clip.copy(keyframes = updatedKeyframes)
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
                    if (clip.id != clipId) clip
                    else clip.copy(keyframes = clip.keyframes.filterNot { it.id == keyframeId })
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
                    if (clip.id != clipId) clip
                    else clip.copy(keyframes = clip.keyframes.filterNot { it.property == property })
                }
            )
        }
        return state.copy(tracks = updatedTracks)
    }

    fun keyframesForProperty(clip: Clip, property: AnimatableProperty): List<Keyframe> {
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
        val propFrames = keyframesForProperty(clip, property)

        if (propFrames.isEmpty()) return defaultValue
        if (clipLocalTimeMs <= propFrames.first().timeOffsetMs) return propFrames.first().value
        if (clipLocalTimeMs >= propFrames.last().timeOffsetMs) return propFrames.last().value

        var prev = propFrames.first()
        var next = propFrames.last()

        for (i in 0 until propFrames.size - 1) {
            val a = propFrames[i]
            val b = propFrames[i + 1]
            if (clipLocalTimeMs in a.timeOffsetMs..b.timeOffsetMs) {
                prev = a
                next = b
                break
            }
        }

        val span = (next.timeOffsetMs - prev.timeOffsetMs).coerceAtLeast(1L)
        val rawT = ((clipLocalTimeMs - prev.timeOffsetMs).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        val easedT = applyEasing(rawT, prev.interpolation)

        return prev.value + (next.value - prev.value) * easedT
    }

    private fun applyEasing(t: Float, type: InterpolationType): Float {
        return when (type) {
            InterpolationType.LINEAR -> t
            InterpolationType.EASE_IN -> t * t
            InterpolationType.EASE_OUT -> 1f - (1f - t) * (1f - t)
            InterpolationType.EASE_IN_OUT -> {
                if (t < 0.5f) 2f * t * t
                else 1f - kotlin.math.pow((-2f * t + 2f).toDouble(), 2.0).toFloat() / 2f
            }
        }
    }
}
