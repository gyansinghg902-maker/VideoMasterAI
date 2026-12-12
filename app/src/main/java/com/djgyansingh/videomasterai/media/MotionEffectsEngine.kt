package com.djgyansingh.videomasterai.engine

import kotlin.math.pow

enum class TransitionType(val label: String, val durationMs: Long = 500L) {
    NONE("None", 0L),
    DISSOLVE("Dissolve", 500L),
    SLIDE_LEFT("Slide", 450L),
    ZOOM_IN("Zoom", 500L)
}

enum class SpeedCurvePreset(val label: String, val points: List<Float>) {
    LINEAR("Uniform", listOf(1.0f, 1.0f, 1.0f, 1.0f, 1.0f)),
    HERO("Hero", listOf(0.4f, 2.2f, 0.5f, 2.5f, 1.0f)),
    BULLET("Bullet", listOf(2.5f, 0.5f, 2.8f, 0.5f, 2.0f)),
    JUMP("Jump", listOf(0.6f, 1.8f, 1.8f, 0.6f, 1.2f))
}

data class KeyframePoint(
    val timeFraction: Float, // 0.0f .. 1.0f (क्लिप के अंदर समय का हिस्सा)
    val scale: Float = 1.0f,
    val rotationDeg: Float = 0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)

data class ClipMotionMeta(
    val clipId: String,
    val speedCurve: SpeedCurvePreset = SpeedCurvePreset.LINEAR,
    val transitionOut: TransitionType = TransitionType.NONE,
    val keyframes: List<KeyframePoint> = listOf(
        KeyframePoint(0.0f, scale = 1.0f),
        KeyframePoint(1.0f, scale = 1.0f)
    )
)

object MotionEffectsEngine {

    // दिए गए समय (0.0 .. 1.0) पर Speed Curve से स्पीड वैल्यू निकालना
    fun sampleSpeed(curve: SpeedCurvePreset, fraction: Float): Float {
        val pts = curve.points
        if (pts.size < 2) return 1.0f
        val clamped = fraction.coerceIn(0f, 0.9999f)
        val scaledIndex = clamped * (pts.size - 1)
        val idx = scaledIndex.toInt()
        val localT = scaledIndex - idx
        // Smooth ease interpolation
        val smoothT = localT * localT * (3f - 2f * localT)
        return pts[idx] + (pts[idx + 1] - pts[idx]) * smoothT
    }

    // दो Keyframes के बीच Scale, Rotation और Offset को Smoothly interpolate करना
    fun sampleKeyframe(keyframes: List<KeyframePoint>, fraction: Float): KeyframePoint {
        if (keyframes.isEmpty()) return KeyframePoint(fraction)
        val sorted = keyframes.sortedBy { it.timeFraction }
        if (fraction <= sorted.first().timeFraction) return sorted.first()
        if (fraction >= sorted.last().timeFraction) return sorted.last()

        for (i in 0 until sorted.size - 1) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (fraction >= a.timeFraction && fraction <= b.timeFraction) {
                val span = (b.timeFraction - a.timeFraction).coerceAtLeast(0.0001f)
                val t = ((fraction - a.timeFraction) / span).coerceIn(0f, 1f)
                val eased = t.toDouble().pow(1.0).toFloat()
                return KeyframePoint(
                    timeFraction = fraction,
                    scale = a.scale + (b.scale - a.scale) * eased,
                    rotationDeg = a.rotationDeg + (b.rotationDeg - a.rotationDeg) * eased,
                    offsetX = a.offsetX + (b.offsetX - a.offsetX) * eased,
                    offsetY = a.offsetY + (b.offsetY - a.offsetY) * eased
                )
            }
        }
        return sorted.last()
    }
}
