package com.motionix.studio.engine.timeline

import com.motionix.studio.core.projectmodel.SpeedConfig
import com.motionix.studio.core.projectmodel.SpeedPoint
import kotlin.math.roundToLong

/**
 * Guarantees strictly monotonic source timestamp mapping across constant and variable Bezier speed curves.
 * Solves `sourceOffset = integral_0^t speed(u) du` using trapezoidal quadrature over 256 samples.
 */
object SpeedRampSolver {
    private const val SAMPLES = 256

    fun sampleInstantSpeed(points: List<SpeedPoint>, constantSpeed: Float, normalizedTime: Float): Float {
        if (points.isEmpty()) return constantSpeed.coerceIn(0.1f, 16f)
        val sorted = points.sortedBy { it.normalizedTime }
        val t = normalizedTime.coerceIn(0f, 1f)
        if (t <= sorted.first().normalizedTime) return sorted.first().speedMultiplier.coerceIn(0.1f, 16f)
        if (t >= sorted.last().normalizedTime) return sorted.last().speedMultiplier.coerceIn(0.1f, 16f)

        for (i in 0 until sorted.lastIndex) {
            val a = sorted[i]
            val b = sorted[i + 1]
            if (t in a.normalizedTime..b.normalizedTime) {
                val span = (b.normalizedTime - a.normalizedTime).coerceAtLeast(1e-5f)
                val u = ((t - a.normalizedTime) / span).toDouble()
                // Smooth cosine/hermite easing between curve speed nodes
                val smooth = u * u * (3.0 - 2.0 * u)
                val v = a.speedMultiplier + (b.speedMultiplier - a.speedMultiplier) * smooth
                return v.toFloat().coerceIn(0.1f, 16f)
            }
        }
        return constantSpeed.coerceIn(0.1f, 16f)
    }

    /**
     * Computes resulting timeline clip duration given a source span [sourceSpanUs] and speed curve.
     * Average speed over normalized timeline time determines duration: T_timeline = sourceSpan / avgSpeed.
     */
    fun computeTimelineDurationUs(sourceSpanUs: Long, speedConfig: SpeedConfig): Long {
        if (sourceSpanUs <= 0L) return 1L
        if (speedConfig.curvePoints.isEmpty()) {
            val speed = speedConfig.constantSpeed.coerceIn(0.1f, 16f)
            return (sourceSpanUs.toDouble() / speed.toDouble()).roundToLong().coerceAtLeast(33_333L)
        }
        val avgSpeed = averageSpeed(speedConfig)
        return (sourceSpanUs.toDouble() / avgSpeed).roundToLong().coerceAtLeast(33_333L)
    }

    fun mapTimelineLocalToSourceOffsetUs(
        timelineLocalUs: Long,
        timelineDurationUs: Long,
        sourceSpanUs: Long,
        speedConfig: SpeedConfig
    ): Long {
        if (timelineDurationUs <= 0L || sourceSpanUs <= 0L) return 0L
        val clampedLocal = timelineLocalUs.coerceIn(0L, timelineDurationUs)
        if (speedConfig.curvePoints.isEmpty()) {
            val frac = clampedLocal.toDouble() / timelineDurationUs.toDouble()
            return (frac * sourceSpanUs.toDouble()).roundToLong().coerceIn(0L, sourceSpanUs)
        }

        val normTarget = clampedLocal.toDouble() / timelineDurationUs.toDouble()
        val integral = DoubleArray(SAMPLES + 1)
        val dt = 1.0 / SAMPLES
        var prevSpeed = sampleInstantSpeed(speedConfig.curvePoints, speedConfig.constantSpeed, 0f).toDouble()
        for (i in 1..SAMPLES) {
            val curSpeed = sampleInstantSpeed(speedConfig.curvePoints, speedConfig.constantSpeed, (i * dt).toFloat()).toDouble()
            integral[i] = integral[i - 1] + 0.5 * (prevSpeed + curSpeed) * dt
            prevSpeed = curSpeed
        }
        val total = integral[SAMPLES].coerceAtLeast(1e-6)
        val scaledIdx = (normTarget * SAMPLES).coerceIn(0.0, SAMPLES.toDouble())
        val i0 = scaledIdx.toInt().coerceIn(0, SAMPLES - 1)
        val frac = scaledIdx - i0
        val interpIntegral = integral[i0] + (integral[i0 + 1] - integral[i0]) * frac
        val normalizedSourceProgress = (interpIntegral / total).coerceIn(0.0, 1.0)
        return (normalizedSourceProgress * sourceSpanUs.toDouble()).roundToLong().coerceIn(0L, sourceSpanUs)
    }

    private fun averageSpeed(speedConfig: SpeedConfig): Double {
        var sum = 0.0
        val dt = 1.0 / SAMPLES
        var prev = sampleInstantSpeed(speedConfig.curvePoints, speedConfig.constantSpeed, 0f).toDouble()
        for (i in 1..SAMPLES) {
            val cur = sampleInstantSpeed(speedConfig.curvePoints, speedConfig.constantSpeed, (i * dt).toFloat()).toDouble()
            sum += 0.5 * (prev + cur) * dt
            prev = cur
        }
        return sum.coerceIn(0.1, 16.0)
    }
}
