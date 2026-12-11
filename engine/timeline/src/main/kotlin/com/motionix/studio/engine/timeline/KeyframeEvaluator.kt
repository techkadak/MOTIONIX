package com.motionix.studio.engine.timeline

import com.motionix.studio.core.projectmodel.AnimatableProperty
import com.motionix.studio.core.projectmodel.BezierHandles
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.EasingType
import com.motionix.studio.core.projectmodel.Keyframe
import com.motionix.studio.core.projectmodel.KeyframeTrack
import com.motionix.studio.core.projectmodel.MotionPathPoint
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

object KeyframeEvaluator {

    fun evaluateProperty(
        tracks: List<KeyframeTrack>,
        property: AnimatableProperty,
        localTimeUs: Long,
        defaultValue: Float
    ): Float {
        val track = tracks.firstOrNull { it.property == property } ?: return defaultValue
        val kfs = track.keyframes
        if (kfs.isEmpty()) return defaultValue
        if (kfs.size == 1 || localTimeUs <= kfs.first().localTimeUs) return kfs.first().value
        if (localTimeUs >= kfs.last().localTimeUs) return kfs.last().value

        // Binary search for enclosing segment
        var low = 0
        var high = kfs.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val t = kfs[mid].localTimeUs
            when {
                t == localTimeUs -> return kfs[mid].value
                t < localTimeUs -> low = mid + 1
                else -> high = mid - 1
            }
        }
        val left = kfs[high.coerceAtLeast(0)]
        val right = kfs[low.coerceAtMost(kfs.lastIndex)]
        val span = (right.localTimeUs - left.localTimeUs).coerceAtLeast(1L)
        val u = ((localTimeUs - left.localTimeUs).toDouble() / span.toDouble()).coerceIn(0.0, 1.0)
        val eased = easeValue(u, left.easing, left.bezierHandles)
        return (left.value + (right.value - left.value) * eased).toFloat()
    }

    fun easeValue(u: Double, easing: EasingType, handles: BezierHandles = BezierHandles()): Double {
        val t = u.coerceIn(0.0, 1.0)
        return when (easing) {
            EasingType.HOLD -> if (t >= 1.0) 1.0 else 0.0
            EasingType.LINEAR -> t
            EasingType.EASE_IN -> t * t * t
            EasingType.EASE_OUT -> 1.0 - (1.0 - t).pow(3.0)
            EasingType.EASE_IN_OUT -> if (t < 0.5) 4.0 * t * t * t else 1.0 - (-2.0 * t + 2.0).pow(3.0) / 2.0
            EasingType.CUBIC_BEZIER -> solveCubicBezier(
                x = t,
                x1 = handles.x1.toDouble().coerceIn(0.0, 1.0),
                y1 = handles.y1.toDouble(),
                x2 = handles.x2.toDouble().coerceIn(0.0, 1.0),
                y2 = handles.y2.toDouble()
            )
            EasingType.SPRING -> {
                if (t == 0.0 || t == 1.0) t
                else 1.0 - exp(-6.5 * t) * cos(2.0 * PI * 2.2 * t)
            }
        }
    }

    /**
     * Solves B_x(s) = x via Newton-Raphson with safe bisection fallback, then evaluates B_y(s).
     */
    fun solveCubicBezier(x: Double, x1: Double, y1: Double, x2: Double, y2: Double): Double {
        if (x <= 0.0) return 0.0
        if (x >= 1.0) return 1.0

        var s = x
        for (i in 0 until 6) {
            val currentX = sampleBezierComponent(s, x1, x2) - x
            if (abs(currentX) < 1e-6) break
            val dx = sampleBezierDerivative(s, x1, x2)
            if (abs(dx) < 1e-6) break
            s = (s - currentX / dx).coerceIn(0.0, 1.0)
        }

        // Bisection refinement guarantees monotonic stability on steep curves
        var lo = 0.0
        var hi = 1.0
        if (abs(sampleBezierComponent(s, x1, x2) - x) > 1e-4) {
            s = x
            for (i in 0 until 16) {
                val midX = sampleBezierComponent(s, x1, x2)
                if (abs(midX - x) < 1e-5) break
                if (x > midX) lo = s else hi = s
                s = 0.5 * (lo + hi)
            }
        }
        return sampleBezierComponent(s, y1, y2)
    }

    private fun sampleBezierComponent(s: Double, p1: Double, p2: Double): Double {
        val inv = 1.0 - s
        return 3.0 * inv * inv * s * p1 + 3.0 * inv * s * s * p2 + s * s * s
    }

    private fun sampleBezierDerivative(s: Double, p1: Double, p2: Double): Double {
        val inv = 1.0 - s
        return 3.0 * inv * inv * p1 + 6.0 * inv * s * (p2 - p1) + 3.0 * s * s * (1.0 - p2)
    }

    data class MotionPathSample(val x: Float, val y: Float, val angleDeg: Float)

    fun evaluateMotionPath(points: List<MotionPathPoint>, progress: Float): MotionPathSample? {
        if (points.size < 2) return null
        val p = progress.coerceIn(0f, 1f)
        val segCount = points.size - 1
        val scaled = p * segCount
        val idx = scaled.toInt().coerceIn(0, segCount - 1)
        val localT = (scaled - idx).toDouble()
        val a = points[idx]
        val b = points[idx + 1]

        val p0x = a.x.toDouble()
        val p0y = a.y.toDouble()
        val p1x = (a.x + a.outHandleX).toDouble()
        val p1y = (a.y + a.outHandleY).toDouble()
        val p2x = (b.x + b.inHandleX).toDouble()
        val p2y = (b.y + b.inHandleY).toDouble()
        val p3x = b.x.toDouble()
        val p3y = b.y.toDouble()

        val inv = 1.0 - localT
        val x = inv.pow(3) * p0x + 3 * inv.pow(2) * localT * p1x + 3 * inv * localT.pow(2) * p2x + localT.pow(3) * p3x
        val y = inv.pow(3) * p0y + 3 * inv.pow(2) * localT * p1y + 3 * inv * localT.pow(2) * p2y + localT.pow(3) * p3y

        val dx = 3 * inv.pow(2) * (p1x - p0x) + 6 * inv * localT * (p2x - p1x) + 3 * localT.pow(2) * (p3x - p2x)
        val dy = 3 * inv.pow(2) * (p1y - p0y) + 6 * inv * localT * (p2y - p1y) + 3 * localT.pow(2) * (p3y - p2y)
        val angle = Math.toDegrees(atan2(dy, dx)).toFloat()
        return MotionPathSample(x.toFloat(), y.toFloat(), angle)
    }

    /**
     * Splits keyframe tracks smoothly at [splitLocalUs], pinning interpolated boundary keyframes
     * so both resulting clips preserve exact motion continuity.
     */
    fun splitKeyframeTracks(
        tracks: List<KeyframeTrack>,
        splitLocalUs: Long
    ): Pair<List<KeyframeTrack>, List<KeyframeTrack>> {
        if (tracks.isEmpty()) return emptyList<KeyframeTrack>() to emptyList()
        val leftTracks = mutableListOf<KeyframeTrack>()
        val rightTracks = mutableListOf<KeyframeTrack>()

        for (track in tracks) {
            val boundaryValue = evaluateProperty(listOf(track), track.property, splitLocalUs, 0f)
            val leftKfs = track.keyframes.filter { it.localTimeUs < splitLocalUs }.toMutableList()
            leftKfs.add(Keyframe("${track.property.name}_split_L", splitLocalUs, boundaryValue, EasingType.LINEAR))

            val rightKfs = mutableListOf(
                Keyframe("${track.property.name}_split_R", 0L, boundaryValue, EasingType.LINEAR)
            )
            track.keyframes.filter { it.localTimeUs > splitLocalUs }.forEach { kf ->
                rightKfs.add(kf.copy(localTimeUs = kf.localTimeUs - splitLocalUs))
            }

            leftTracks.add(KeyframeTrack(track.property, leftKfs))
            rightTracks.add(KeyframeTrack(track.property, rightKfs))
        }
        return leftTracks to rightTracks
    }

    fun evaluateEvaluatedClipValues(clip: Clip, localTimeUs: Long): Map<AnimatableProperty, Float> {
        val result = HashMap<AnimatableProperty, Float>()
        result[AnimatableProperty.POS_X] = evaluateProperty(clip.keyframeTracks, AnimatableProperty.POS_X, localTimeUs, clip.transform.posX)
        result[AnimatableProperty.POS_Y] = evaluateProperty(clip.keyframeTracks, AnimatableProperty.POS_Y, localTimeUs, clip.transform.posY)
        result[AnimatableProperty.SCALE_X] = evaluateProperty(clip.keyframeTracks, AnimatableProperty.SCALE_X, localTimeUs, clip.transform.scaleX)
        result[AnimatableProperty.SCALE_Y] = evaluateProperty(clip.keyframeTracks, AnimatableProperty.SCALE_Y, localTimeUs, clip.transform.scaleY)
        result[AnimatableProperty.ROTATION_DEG] = evaluateProperty(clip.keyframeTracks, AnimatableProperty.ROTATION_DEG, localTimeUs, clip.transform.rotationDeg)
        result[AnimatableProperty.OPACITY] = evaluateProperty(clip.keyframeTracks, AnimatableProperty.OPACITY, localTimeUs, clip.opacity)
        result[AnimatableProperty.AUDIO_VOLUME] = evaluateProperty(clip.keyframeTracks, AnimatableProperty.AUDIO_VOLUME, localTimeUs, clip.audioSpec.volume)
        result[AnimatableProperty.AUDIO_PAN] = evaluateProperty(clip.keyframeTracks, AnimatableProperty.AUDIO_PAN, localTimeUs, clip.audioSpec.pan)
        return result
    }
}
