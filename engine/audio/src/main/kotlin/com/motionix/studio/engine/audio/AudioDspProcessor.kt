package com.motionix.studio.engine.audio

import com.motionix.studio.core.projectmodel.AudioAutomation
import com.motionix.studio.core.projectmodel.AudioEqBand
import com.motionix.studio.core.projectmodel.ClipAudioSpec
import com.motionix.studio.core.projectmodel.CompressorSpec
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Pure-Kotlin 48kHz Stereo Float32 Audio DSP Processor.
 * Shared identically between real-time preview AudioTrack output and offline AAC export muxing.
 */
object AudioDspProcessor {
    const val SAMPLE_RATE = 48_000

    fun computeFadeGain(
        localTimeUs: Long,
        clipDurationUs: Long,
        fadeInUs: Long,
        fadeOutUs: Long
    ): Float {
        if (clipDurationUs <= 0L) return 1f
        var gain = 1f
        if (fadeInUs > 0L && localTimeUs < fadeInUs) {
            val u = (localTimeUs.toDouble() / fadeInUs.toDouble()).coerceIn(0.0, 1.0)
            // Smooth equal-power half-sine fade
            gain *= sin(u * PI * 0.5).toFloat()
        }
        val distFromEnd = clipDurationUs - localTimeUs
        if (fadeOutUs > 0L && distFromEnd < fadeOutUs) {
            val u = (distFromEnd.toDouble() / fadeOutUs.toDouble()).coerceIn(0.0, 1.0)
            gain *= sin(u * PI * 0.5).toFloat()
        }
        return gain.coerceIn(0f, 1f)
    }

    fun equalPowerCrossfadePair(progress: Float): Pair<Float, Float> {
        val p = progress.coerceIn(0f, 1f).toDouble()
        val gOut = cos(p * PI * 0.5).toFloat()
        val gIn = sin(p * PI * 0.5).toFloat()
        return gOut to gIn
    }

    fun computePanGains(pan: Float): Pair<Float, Float> {
        val p = pan.coerceIn(-1f, 1f)
        val angle = ((p + 1f) * 0.5f) * (PI.toFloat() * 0.5f)
        return cos(angle) to sin(angle)
    }

    class BiquadFilter {
        private var b0 = 1.0
        private var b1 = 0.0
        private var b2 = 0.0
        private var a1 = 0.0
        private var a2 = 0.0
        private var z1L = 0.0
        private var z2L = 0.0
        private var z1R = 0.0
        private var z2R = 0.0

        fun configurePeakingEq(freqHz: Float, gainDb: Float, q: Float, sampleRate: Int = SAMPLE_RATE) {
            if (abs(gainDb) < 0.05f) {
                b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
                return
            }
            val a = 10.0.pow(gainDb.toDouble() / 40.0)
            val w0 = 2.0 * PI * freqHz.toDouble().coerceIn(20.0, sampleRate * 0.45) / sampleRate
            val alpha = sin(w0) / (2.0 * q.toDouble().coerceIn(0.3, 8.0))
            val cosW0 = cos(w0)
            val a0 = 1.0 + alpha / a
            b0 = (1.0 + alpha * a) / a0
            b1 = (-2.0 * cosW0) / a0
            b2 = (1.0 - alpha * a) / a0
            a1 = (-2.0 * cosW0) / a0
            a2 = (1.0 - alpha / a) / a0
        }

        fun processStereo(left: Float, right: Float): Pair<Float, Float> {
            val outL = b0 * left + z1L
            z1L = b1 * left - a1 * outL + z2L
            z2L = b2 * left - a2 * outL

            val outR = b0 * right + z1R
            z1R = b1 * right - a1 * outR + z2R
            z2R = b2 * right - a2 * outR
            return outL.toFloat() to outR.toFloat()
        }
    }

    class StereoCompressorLimiter(private val sampleRate: Int = SAMPLE_RATE) {
        private var envelope = 0.0

        fun processBuffer(
            left: FloatArray,
            right: FloatArray,
            spec: CompressorSpec,
            brickwallCeiling: Float = 0.96f
        ) {
            val attackCoeff = kotlin.math.exp(-1.0 / (max(1f, spec.attackMs) * 0.001 * sampleRate))
            val releaseCoeff = kotlin.math.exp(-1.0 / (max(5f, spec.releaseMs) * 0.001 * sampleRate))
            val makeupLinear = 10.0.pow(spec.makeupGainDb / 20.0)

            for (i in left.indices) {
                var l = left[i].toDouble()
                var r = right[i].toDouble()

                if (spec.enabled) {
                    val peak = max(abs(l), abs(r))
                    envelope = if (peak > envelope) {
                        attackCoeff * envelope + (1.0 - attackCoeff) * peak
                    } else {
                        releaseCoeff * envelope + (1.0 - releaseCoeff) * peak
                    }
                    val envDb = 20.0 * kotlin.math.log10(max(envelope, 1e-6))
                    var gainDb = 0.0
                    if (envDb > spec.thresholdDb) {
                        val over = envDb - spec.thresholdDb
                        gainDb = over * (1.0 / spec.ratio.coerceAtLeast(1f) - 1.0)
                    }
                    val totalGain = 10.0.pow(gainDb / 20.0) * makeupLinear
                    l *= totalGain
                    r *= totalGain
                }

                // Soft-knee brickwall limiter preventing 0 dBFS digital clipping
                left[i] = tanh(l / brickwallCeiling).toFloat() * brickwallCeiling
                right[i] = tanh(r / brickwallCeiling).toFloat() * brickwallCeiling
            }
        }
    }

    /**
     * Detects musical beat onset timestamps (microseconds) from 48kHz mono PCM via spectral energy flux.
     */
    fun detectBeatOnsetsUs(monoSamples: FloatArray, sampleRate: Int = SAMPLE_RATE): List<Long> {
        if (monoSamples.size < sampleRate / 2) return emptyList()
        val windowSize = 1024
        val hopSize = 512
        val energies = mutableListOf<Double>()
        var i = 0
        while (i + windowSize < monoSamples.size) {
            var sum = 0.0
            for (k in 0 until windowSize) {
                val s = monoSamples[i + k].toDouble()
                sum += s * s
            }
            energies.add(sqrt(sum / windowSize))
            i += hopSize
        }

        val beats = mutableListOf<Long>()
        val historyWin = 20
        val minSpacingUs = 280_000L // max ~214 BPM
        var lastBeatUs = -minSpacingUs

        for (idx in historyWin until energies.size) {
            var avg = 0.0
            for (h in (idx - historyWin) until idx) avg += energies[h]
            avg /= historyWin
            val cur = energies[idx]
            if (cur > avg * 1.48 && cur > 0.04) {
                val timeUs = ((idx.toLong() * hopSize) * 1_000_000L) / sampleRate
                if (timeUs - lastBeatUs >= minSpacingUs) {
                    beats.add(timeUs)
                    lastBeatUs = timeUs
                }
            }
        }
        return beats
    }

    /**
     * WSOLA-style overlap-add time-stretcher preserving vocal/musical pitch across speed changes [0.25x .. 4.0x].
     */
    fun timeStretchPreservePitch(
        inputMono: FloatArray,
        speedMultiplier: Float,
        sampleRate: Int = SAMPLE_RATE
    ): FloatArray {
        val speed = speedMultiplier.coerceIn(0.25f, 4.0f)
        if (abs(speed - 1.0f) < 0.02f || inputMono.size < 2048) return inputMono

        val frameLen = (sampleRate * 0.040).toInt() // 40ms grain
        val hopOut = frameLen / 2
        val hopIn = (hopOut * speed).toInt().coerceAtLeast(1)
        val outSize = (inputMono.size / speed).toInt().coerceAtLeast(frameLen)
        val output = FloatArray(outSize)
        val weight = FloatArray(outSize)

        val hann = FloatArray(frameLen) { idx ->
            (0.5 * (1.0 - cos(2.0 * PI * idx / (frameLen - 1)))).toFloat()
        }

        var inPos = 0
        var outPos = 0
        while (inPos + frameLen < inputMono.size && outPos + frameLen < outSize) {
            for (k in 0 until frameLen) {
                output[outPos + k] += inputMono[inPos + k] * hann[k]
                weight[outPos + k] += hann[k]
            }
            inPos += hopIn
            outPos += hopOut
        }
        for (i in output.indices) {
            if (weight[i] > 1e-4f) output[i] /= weight[i]
        }
        return output
    }

    fun applySpectralNoiseGate(samples: FloatArray, amount: Float) {
        if (amount <= 0.01f) return
        val thresh = 0.012f * amount.coerceIn(0f, 1f)
        for (i in samples.indices) {
            val absV = abs(samples[i])
            if (absV < thresh) {
                val attenuation = (absV / thresh).coerceIn(0f, 1f)
                samples[i] *= attenuation * attenuation * (1f - 0.85f * amount)
            }
        }
    }

    fun applyReverbAndDelay(left: FloatArray, right: FloatArray, automation: AudioAutomation, sampleRate: Int = SAMPLE_RATE) {
        val rev = automation.reverbMix.coerceIn(0f, 1f)
        val del = automation.delayMix.coerceIn(0f, 1f)
        if (rev <= 0.01f && del <= 0.01f) return

        val delaySamples = ((automation.delayTimeMs * 0.001f) * sampleRate).toInt().coerceIn(240, sampleRate)
        if (del > 0.01f) {
            for (i in delaySamples until left.size) {
                left[i] = (left[i] + left[i - delaySamples] * 0.42f * del).coerceIn(-1f, 1f)
                right[i] = (right[i] + right[i - delaySamples] * 0.38f * del).coerceIn(-1f, 1f)
            }
        }
        if (rev > 0.01f) {
            val tap1 = (0.0297f * sampleRate).toInt()
            val tap2 = (0.0431f * sampleRate).toInt()
            for (i in tap2 until left.size) {
                val wetL = (left[i - tap1] * 0.45f + right[i - tap2] * 0.32f) * rev
                val wetR = (right[i - tap1] * 0.45f + left[i - tap2] * 0.32f) * rev
                left[i] = (left[i] + wetL).coerceIn(-1f, 1f)
                right[i] = (right[i] + wetR).coerceIn(-1f, 1f)
            }
        }
    }

    fun applyEqStack(left: FloatArray, right: FloatArray, bands: List<AudioEqBand>) {
        if (bands.none { abs(it.gainDb) >= 0.05f }) return
        val filters = bands.map { band ->
            BiquadFilter().apply { configurePeakingEq(band.frequencyHz, band.gainDb, band.q) }
        }
        for (i in left.indices) {
            var l = left[i]
            var r = right[i]
            for (f in filters) {
                val (nl, nr) = f.processStereo(l, r)
                l = nl; r = nr
            }
            left[i] = l; right[i] = r
        }
    }
}
