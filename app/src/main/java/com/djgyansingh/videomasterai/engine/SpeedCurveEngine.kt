package com.djgyansingh.videomasterai.engine

import com.djgyansingh.videomasterai.model.Clip
import com.djgyansingh.videomasterai.model.SpeedCurveType
import com.djgyansingh.videomasterai.model.SpeedPoint
import com.djgyansingh.videomasterai.model.TimelineState

class SpeedCurveEngine {

    fun presetPoints(type: SpeedCurveType, customMultiplier: Float = 1f): List<SpeedPoint> {
        return when (type) {
            SpeedCurveType.NORMAL -> listOf(
                SpeedPoint(0.0f, 1.0f),
                SpeedPoint(1.0f, 1.0f)
            )
            SpeedCurveType.CUSTOM -> {
                val clamped = customMultiplier.coerceIn(0.25f, 4.0f)
                listOf(
                    SpeedPoint(0.0f, clamped),
                    SpeedPoint(1.0f, clamped)
                )
            }
            SpeedCurveType.MONTAGE -> listOf(
                SpeedPoint(0.0f, 0.5f),
                SpeedPoint(0.25f, 2.2f),
                SpeedPoint(0.5f, 0.6f),
                SpeedPoint(0.75f, 2.5f),
                SpeedPoint(1.0f, 1.0f)
            )
            SpeedCurveType.HERO -> listOf(
                SpeedPoint(0.0f, 1.4f),
                SpeedPoint(0.35f, 0.35f),
                SpeedPoint(0.7f, 0.35f),
                SpeedPoint(1.0f, 1.5f)
            )
            SpeedCurveType.BULLET -> listOf(
                SpeedPoint(0.0f, 0.4f),
                SpeedPoint(0.4f, 3.0f),
                SpeedPoint(0.6f, 0.4f),
                SpeedPoint(1.0f, 2.0f)
            )
            SpeedCurveType.JUMP_CUT -> listOf(
                SpeedPoint(0.0f, 1.0f),
                SpeedPoint(0.48f, 1.0f),
                SpeedPoint(0.5f, 2.8f),
                SpeedPoint(0.52f, 1.0f),
                SpeedPoint(1.0f, 1.0f)
            )
            SpeedCurveType.FLASH_IN -> listOf(
                SpeedPoint(0.0f, 3.0f),
                SpeedPoint(0.2f, 0.5f),
                SpeedPoint(0.8f, 1.0f),
                SpeedPoint(1.0f, 1.8f)
            )
        }
    }

    fun applySpeedCurve(
        state: TimelineState,
        clipId: String,
        curveType: SpeedCurveType,
        customMultiplier: Float = 1f,
        customPoints: List<SpeedPoint>? = null
    ): TimelineState {
        val points = customPoints?.takeIf { it.isNotEmpty() }
            ?.sortedBy { it.normalizedPosition }
            ?: presetPoints(curveType, customMultiplier)

        val averageSpeed = points.map { it.speedMultiplier }.average().toFloat().coerceIn(0.25f, 4.0f)

        val updatedTracks = state.tracks.map { track ->
            if (track.isLocked) return@map track
            track.copy(
                clips = track.clips.map { clip ->
                    if (clip.id != clipId) return@map clip
                    val oldDuration = clip.durationMs.coerceAtLeast(100L)
                    val baseSourceDuration = (clip.sourceEndOffsetMs?.minus(clip.sourceStartOffsetMs))
                        ?.coerceAtLeast(100L)
                        ?: oldDuration

                    val adjustedDuration = (baseSourceDuration / averageSpeed).toLong().coerceAtLeast(100L)
                    val ratio = adjustedDuration.toFloat() / oldDuration.toFloat()
                    val scaledKeyframes = clip.keyframes.map { kf ->
                        kf.copy(
                            timeOffsetMs = (kf.timeOffsetMs * ratio)
                                .toLong()
                                .coerceIn(0L, adjustedDuration)
                        )
                    }

                    clip.copy(
                        speedCurveType = curveType,
                        customSpeedFactor = averageSpeed,
                        durationMs = adjustedDuration,
                        keyframes = scaledKeyframes
                    )
                }
            )
        }

        return TimelineController().recalculateDuration(state.copy(tracks = updatedTracks))
    }

    fun speedAtNormalizedPosition(
        clip: Clip,
        normalizedPos: Float,
        customPoints: List<SpeedPoint>? = null
    ): Float {
        val clampedPos = normalizedPos.coerceIn(0f, 1f)
        val points = (customPoints ?: presetPoints(clip.speedCurveType, clip.customSpeedFactor))
            .sortedBy { it.normalizedPosition }

        if (points.isEmpty()) return clip.customSpeedFactor.coerceIn(0.25f, 4.0f)
        if (clampedPos <= points.first().normalizedPosition) return points.first().speedMultiplier
        if (clampedPos >= points.last().normalizedPosition) return points.last().speedMultiplier

        for (i in 0 until points.size - 1) {
            val a = points[i]
            val b = points[i + 1]
            if (clampedPos in a.normalizedPosition..b.normalizedPosition) {
                val span = (b.normalizedPosition - a.normalizedPosition).coerceAtLeast(0.0001f)
                val t = ((clampedPos - a.normalizedPosition) / span).coerceIn(0f, 1f)
                return a.speedMultiplier + (b.speedMultiplier - a.speedMultiplier) * t
            }
        }
        return points.last().speedMultiplier
    }
}
