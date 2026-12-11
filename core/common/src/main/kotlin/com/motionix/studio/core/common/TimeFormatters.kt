package com.motionix.studio.core.common

import kotlin.math.roundToLong

object TimeFormatters {
    const val US_PER_MS: Long = 1_000L
    const val US_PER_SEC: Long = 1_000_000L

    fun formatDuration(us: Long, showFrames: Boolean = false, fps: Double = 30.0): String {
        val safeUs = us.coerceAtLeast(0L)
        val totalSeconds = safeUs / US_PER_SEC
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        val remUs = safeUs % US_PER_SEC
        return if (showFrames && fps > 0.0) {
            val frame = ((remUs.toDouble() / US_PER_SEC) * fps).toInt().coerceAtLeast(0)
            if (hours > 0) {
                "%02d:%02d:%02d:%02d".format(hours, minutes, seconds, frame)
            } else {
                "%02d:%02d:%02d".format(minutes, seconds, frame)
            }
        } else {
            val centis = (remUs / 10_000L).toInt().coerceIn(0, 99)
            if (hours > 0) {
                "%02d:%02d:%02d.%02d".format(hours, minutes, seconds, centis)
            } else {
                "%02d:%02d.%02d".format(minutes, seconds, centis)
            }
        }
    }

    fun frameDurationUs(fps: Double): Long {
        require(fps > 0.0) { "fps must be positive" }
        return (US_PER_SEC.toDouble() / fps).roundToLong().coerceAtLeast(1L)
    }

    fun snapToFrameGrid(timeUs: Long, fps: Double): Long {
        if (fps <= 0.0) return timeUs.coerceAtLeast(0L)
        val frameDur = US_PER_SEC.toDouble() / fps
        val idx = (timeUs.coerceAtLeast(0L).toDouble() / frameDur).roundToLong()
        return (idx * frameDur).roundToLong().coerceAtLeast(0L)
    }

    fun usToFrameIndex(timeUs: Long, fps: Double): Long {
        if (fps <= 0.0) return 0L
        return ((timeUs.coerceAtLeast(0L).toDouble() * fps) / US_PER_SEC.toDouble()).toLong()
    }

    fun frameIndexToUs(frameIndex: Long, fps: Double): Long {
        if (fps <= 0.0) return 0L
        return ((frameIndex.coerceAtLeast(0L).toDouble() / fps) * US_PER_SEC.toDouble()).roundToLong()
    }
}
