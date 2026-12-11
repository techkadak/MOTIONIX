package com.motionix.studio.engine.audio

import com.motionix.studio.core.projectmodel.CompressorSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.sin

class AudioDspTest {
    @Test
    fun `equalPowerCrossfadePair maintains unit energy sum`() {
        for (i in 0..10) {
            val (gOut, gIn) = AudioDspProcessor.equalPowerCrossfadePair(i / 10f)
            val energy = gOut * gOut + gIn * gIn
            assertEquals(1.0f, energy, 1e-4f)
        }
    }

    @Test
    fun `biquad EQ and limiter output stays finite and below ceiling`() {
        val left = FloatArray(2048) { idx -> sin(2.0 * Math.PI * 440.0 * idx / 48000.0).toFloat() * 1.6f }
        val right = left.copyOf()
        val limiter = AudioDspProcessor.StereoCompressorLimiter()
        limiter.processBuffer(left, right, CompressorSpec(enabled = true, thresholdDb = -12f, ratio = 4f))
        assertTrue(left.all { it.isFinite() && abs(it) <= 0.97f })
    }

    @Test
    fun `beat onset detector finds periodic drum transients`() {
        val sr = 48000
        val samples = FloatArray(sr * 3)
        // Inject 3 kicks at 0.5s, 1.2s, 1.9s
        for (sec in listOf(0.5, 1.2, 1.9)) {
            val start = (sec * sr).toInt()
            for (k in 0 until 2000) {
                samples[start + k] = 0.9f * sin(2.0 * Math.PI * 75.0 * k / sr).toFloat()
            }
        }
        val beats = AudioDspProcessor.detectBeatOnsetsUs(samples, sr)
        assertTrue("Expected >= 2 detected beats, got ${beats.size}", beats.size >= 2)
    }

    @Test
    fun `timeStretchPreservePitch scales buffer length proportionally`() {
        val input = FloatArray(24000) { idx -> sin(2.0 * Math.PI * 220.0 * idx / 48000.0).toFloat() }
        val halfSpeed = AudioDspProcessor.timeStretchPreservePitch(input, 0.5f)
        assertTrue(halfSpeed.size > input.size * 1.8)
    }
}
