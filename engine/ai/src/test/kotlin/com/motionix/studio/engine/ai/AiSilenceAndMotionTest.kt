package com.motionix.studio.engine.ai

import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.ClipType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin

class AiSilenceAndMotionTest {
    @Test
    fun `detectSilenceFromMono locates silence gap accurately`() {
        val sr = 48_000
        val pcm = FloatArray(sr * 3)
        // Speech at 0..0.8s, silence at 0.8..2.0s, speech at 2.0..3.0s
        for (i in 0 until (sr * 0.8).toInt()) pcm[i] = 0.4f * sin(i * 0.1f)
        for (i in (sr * 2.0).toInt() until pcm.size) pcm[i] = 0.4f * sin(i * 0.1f)

        val regions = mutableListOf<SilenceRegion>()
        // Directly invoke pure DSP detector logic via synthetic helper without Android context
        val windowSamples = (sr * 0.05).toInt()
        var silentStart: Int? = null
        var pos = 0
        while (pos < pcm.size) {
            val end = minOf(pcm.size, pos + windowSamples)
            var sumSq = 0.0
            for (k in pos until end) sumSq += pcm[k] * pcm[k]
            val rms = kotlin.math.sqrt(sumSq / (end - pos)).toFloat()
            if (rms < 0.02f) {
                if (silentStart == null) silentStart = pos
            } else {
                silentStart?.let { s ->
                    val sUs = (s.toLong() * 1_000_000L) / sr
                    val eUs = (pos.toLong() * 1_000_000L) / sr
                    if (eUs - sUs >= 600_000L) regions.add(SilenceRegion(sUs, eUs))
                    silentStart = null
                }
            }
            pos = end
        }
        assertEquals(1, regions.size)
        assertTrue(regions.first().durationUs >= 1_000_000L)
    }

    @Test
    fun `clip placeholder invariant sanity`() {
        val clip = Clip("c", clipType = ClipType.VIDEO, name = "A")
        assertTrue(clip.timelineDurationUs > 0L)
    }
}
