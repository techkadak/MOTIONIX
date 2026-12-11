package com.motionix.studio.engine.ai

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.motionix.studio.core.common.AppError
import com.motionix.studio.core.common.AppResult
import com.motionix.studio.core.projectmodel.AnimatableProperty
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.EasingType
import com.motionix.studio.core.projectmodel.Keyframe
import com.motionix.studio.core.projectmodel.KeyframeTrack
import com.motionix.studio.engine.audio.AudioDspProcessor
import com.motionix.studio.engine.audio.MultitrackAudioEngine
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

data class SilenceRegion(val startUs: Long, val endUs: Long) {
    val durationUs: Long get() = endUs - startUs
}

data class SceneCutCandidate(val timeUs: Long, val confidence: Float)

data class OpticalFlowVector(val dx: Float, val dy: Float)

@Singleton
class OnDeviceAiEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioEngine: MultitrackAudioEngine
) {
    /**
     * 100% On-Device Silence Detection scanning real decoded PCM energy frames.
     */
    suspend fun detectSilenceRegions(
        uriString: String,
        thresholdLinear: Float = 0.018f,
        minSilenceDurationUs: Long = 600_000L
    ): AppResult<List<SilenceRegion>> = withContext(Dispatchers.IO) {
        val pcm = audioEngine.decodeClipPcmStereo(uriString)
            ?: return@withContext AppResult.Error(AppError.CodecUnsupported("Clip has no decodable audio track"))
        val regions = detectSilenceFromMono(pcm.first, AudioDspProcessor.SAMPLE_RATE, thresholdLinear, minSilenceDurationUs)
        AppResult.Success(regions)
    }

    fun detectSilenceFromMono(
        mono: FloatArray,
        sampleRate: Int,
        thresholdLinear: Float = 0.018f,
        minSilenceDurationUs: Long = 600_000L
    ): List<SilenceRegion> {
        val windowSamples = (sampleRate * 0.05).toInt().coerceAtLeast(256)
        val regions = mutableListOf<SilenceRegion>()
        var silentStartSample: Int? = null
        var pos = 0
        while (pos < mono.size) {
            val end = min(mono.size, pos + windowSamples)
            var sumSq = 0.0
            for (i in pos until end) {
                val v = mono[i].toDouble()
                sumSq += v * v
            }
            val rms = kotlin.math.sqrt(sumSq / max(1, end - pos)).toFloat()
            if (rms < thresholdLinear) {
                if (silentStartSample == null) silentStartSample = pos
            } else {
                silentStartSample?.let { startS ->
                    val startUs = (startS.toLong() * 1_000_000L) / sampleRate
                    val endUs = (pos.toLong() * 1_000_000L) / sampleRate
                    if (endUs - startUs >= minSilenceDurationUs) {
                        regions.add(SilenceRegion(startUs, endUs))
                    }
                    silentStartSample = null
                }
            }
            pos = end
        }
        silentStartSample?.let { startS ->
            val startUs = (startS.toLong() * 1_000_000L) / sampleRate
            val endUs = (mono.size.toLong() * 1_000_000L) / sampleRate
            if (endUs - startUs >= minSilenceDurationUs) regions.add(SilenceRegion(startUs, endUs))
        }
        return regions
    }

    /**
     * 100% On-Device Scene / Shot Cut Detector via luma histogram & SAD frame differences.
     */
    suspend fun detectSceneCuts(
        uriString: String,
        durationUs: Long,
        sampleStepUs: Long = 400_000L,
        deltaThreshold: Float = 0.28f
    ): AppResult<List<SceneCutCandidate>> = withContext(Dispatchers.IO) {
        val mmr = MediaMetadataRetriever()
        val cuts = mutableListOf<SceneCutCandidate>()
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") mmr.setDataSource(uri.path) else mmr.setDataSource(context, uri)
            var prevLuma: FloatArray? = null
            var t = 0L
            while (t < durationUs) {
                val bmp = mmr.getFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) {
                    val cur = downsampleLumaGrid(bmp, 24, 24)
                    bmp.recycle()
                    prevLuma?.let { prev ->
                        val sad = cur.indices.sumOf { abs(cur[it] - prev[it]).toDouble() }.toFloat() / cur.size
                        if (sad >= deltaThreshold) {
                            cuts.add(SceneCutCandidate(t, (sad / deltaThreshold).coerceIn(0f, 1f)))
                        }
                    }
                    prevLuma = cur
                }
                t += sampleStepUs
            }
            AppResult.Success(cuts)
        } catch (t: Throwable) {
            AppResult.Error(AppError.CodecUnsupported("Scene detection failed: ${t.message}"))
        } finally {
            runCatching { mmr.release() }
        }
    }

    /**
     * 100% On-Device Smart Auto-Reframe tracking visual saliency/edge centroid across frames
     * and emitting smooth editable POS_X keyframes.
     */
    suspend fun generateAutoReframeKeyframes(clip: Clip, uriString: String): AppResult<List<KeyframeTrack>> = withContext(Dispatchers.IO) {
        val mmr = MediaMetadataRetriever()
        val kfs = mutableListOf<Keyframe>()
        try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") mmr.setDataSource(uri.path) else mmr.setDataSource(context, uri)
            val steps = 8
            val span = (clip.sourceOutUs - clip.sourceInUs).coerceAtLeast(100_000L)
            for (i in 0..steps) {
                val localUs = (clip.timelineDurationUs * i) / steps
                val srcUs = clip.sourceInUs + (span * i) / steps
                val bmp = mmr.getFrameAtTime(srcUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (bmp != null) {
                    val centroidX = computeSaliencyCenterX(bmp)
                    bmp.recycle()
                    val shiftX = ((0.5f - centroidX) * 0.45f).coerceIn(-0.28f, 0.28f)
                    kfs.add(Keyframe("reframe_$i", localUs, shiftX, EasingType.EASE_IN_OUT))
                }
            }
            AppResult.Success(listOf(KeyframeTrack(AnimatableProperty.POS_X, kfs)))
        } catch (t: Throwable) {
            AppResult.Error(AppError.CodecUnsupported("Auto-Reframe failed: ${t.message}"))
        } finally {
            runCatching { mmr.release() }
        }
    }

    /**
     * 100% On-Device Edge-Aware Subject Cutout / Matte Generator (offline saliency + center-weighted contrast).
     */
    fun generateOnDeviceSubjectMatte(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        source.getPixels(pixels, 0, w, 0, 0, w, h)

        // Estimate background edge color from border strips
        var bgR = 0L; var bgG = 0L; var bgB = 0L; var borderCount = 0
        for (x in 0 until w) {
            val top = pixels[x]
            val bot = pixels[(h - 1) * w + x]
            bgR += Color.red(top) + Color.red(bot)
            bgG += Color.green(top) + Color.green(bot)
            bgB += Color.blue(top) + Color.blue(bot)
            borderCount += 2
        }
        val avgR = (bgR / max(1, borderCount)).toFloat()
        val avgG = (bgG / max(1, borderCount)).toFloat()
        val avgB = (bgB / max(1, borderCount)).toFloat()

        for (y in 0 until h) {
            val ny = (y / h.toFloat()) - 0.5f
            for (x in 0 until w) {
                val nx = (x / w.toFloat()) - 0.5f
                val px = pixels[y * w + x]
                val distColor = hypot(
                    hypot(Color.red(px) - avgR, Color.green(px) - avgG),
                    Color.blue(px) - avgB
                ) / 441f
                val centerBias = (1f - hypot(nx, ny) * 1.1f).coerceIn(0f, 1f)
                val fgScore = distColor * 0.72f + centerBias * 0.35f
                val alpha = ((fgScore - 0.24f) / 0.14f).coerceIn(0f, 1f)
                pixels[y * w + x] = Color.argb((alpha * 255).toInt(), Color.red(px), Color.green(px), Color.blue(px))
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Pure block-matching optical-flow intermediate frame synthesis for slow-motion frame interpolation.
     */
    fun synthesizeOpticalFlowFrame(frameA: Bitmap, frameB: Bitmap, alpha: Float): Bitmap {
        val w = min(frameA.width, frameB.width)
        val h = min(frameA.height, frameB.height)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixA = IntArray(w * h)
        val pixB = IntArray(w * h)
        val pixOut = IntArray(w * h)
        frameA.getPixels(pixA, 0, w, 0, 0, w, h)
        frameB.getPixels(pixB, 0, w, 0, 0, w, h)

        val t = alpha.coerceIn(0f, 1f)
        val blockSize = 8
        val searchRadius = 4

        for (by in 0 until h step blockSize) {
            for (bx in 0 until w step blockSize) {
                var bestDx = 0
                var bestDy = 0
                var bestSad = Int.MAX_VALUE

                for (dy in -searchRadius..searchRadius step 2) {
                    for (dx in -searchRadius..searchRadius step 2) {
                        var sad = 0
                        for (yy in 0 until blockSize step 2) {
                            val ay = (by + yy).coerceIn(0, h - 1)
                            val byy = (ay + dy).coerceIn(0, h - 1)
                            for (xx in 0 until blockSize step 2) {
                                val ax = (bx + xx).coerceIn(0, w - 1)
                                val bxx = (ax + dx).coerceIn(0, w - 1)
                                val ca = pixA[ay * w + ax]
                                val cb = pixB[byy * w + bxx]
                                sad += abs(Color.red(ca) - Color.red(cb)) +
                                    abs(Color.green(ca) - Color.green(cb)) +
                                    abs(Color.blue(ca) - Color.blue(cb))
                            }
                        }
                        if (sad < bestSad) {
                            bestSad = sad; bestDx = dx; bestDy = dy
                        }
                    }
                }

                for (yy in 0 until blockSize) {
                    val y = by + yy
                    if (y >= h) break
                    for (xx in 0 until blockSize) {
                        val x = bx + xx
                        if (x >= w) break
                        val sxA = (x - bestDx * t).toInt().coerceIn(0, w - 1)
                        val syA = (y - bestDy * t).toInt().coerceIn(0, h - 1)
                        val sxB = (x + bestDx * (1f - t)).toInt().coerceIn(0, w - 1)
                        val syB = (y + bestDy * (1f - t)).toInt().coerceIn(0, h - 1)
                        val ca = pixA[syA * w + sxA]
                        val cb = pixB[syB * w + sxB]
                        val r = (Color.red(ca) * (1f - t) + Color.red(cb) * t).toInt().coerceIn(0, 255)
                        val g = (Color.green(ca) * (1f - t) + Color.green(cb) * t).toInt().coerceIn(0, 255)
                        val b = (Color.blue(ca) * (1f - t) + Color.blue(cb) * t).toInt().coerceIn(0, 255)
                        pixOut[y * w + x] = Color.argb(255, r, g, b)
                    }
                }
            }
        }
        out.setPixels(pixOut, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Synthesizes real spoken narration offline via Android TextToSpeech directly to a WAV file.
     */
    suspend fun synthesizeSpeechToWav(
        text: String,
        projectId: String,
        locale: Locale = Locale.getDefault()
    ): AppResult<File> = withContext(Dispatchers.Main) {
        if (text.isBlank()) return@withContext AppResult.Error(AppError.Validation("Enter narration script text"))
        val dir = File(context.filesDir, "tts/$projectId").apply { mkdirs() }
        val outFile = File(dir, "tts_${System.currentTimeMillis()}.wav")

        suspendCancellableCoroutine<AppResult<File>> { cont ->
            var tts: TextToSpeech? = null
            tts = TextToSpeech(context) { status ->
                if (status != TextToSpeech.SUCCESS) {
                    runCatching { tts?.shutdown() }
                    if (cont.isActive) cont.resume(AppResult.Error(AppError.CodecUnsupported("Android Text-to-Speech engine unavailable on this device")))
                    return@TextToSpeech
                }
                tts?.language = locale
                val uttId = UUID.randomUUID().toString()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) = Unit
                    override fun onDone(utteranceId: String?) {
                        runCatching { tts?.shutdown() }
                        if (cont.isActive) {
                            if (outFile.exists() && outFile.length() > 44L) cont.resume(AppResult.Success(outFile))
                            else cont.resume(AppResult.Error(AppError.Storage("TTS output file empty")))
                        }
                    }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        runCatching { tts?.shutdown() }
                        if (cont.isActive) cont.resume(AppResult.Error(AppError.Unknown("TTS synthesis failed")))
                    }
                })
                tts?.synthesizeToFile(text, Bundle(), outFile, uttId)
            }
            cont.invokeOnCancellation { runCatching { tts?.shutdown() } }
        }
    }

    private fun downsampleLumaGrid(bmp: Bitmap, gw: Int, gh: Int): FloatArray {
        val scaled = Bitmap.createScaledBitmap(bmp, gw, gh, false)
        val px = IntArray(gw * gh)
        scaled.getPixels(px, 0, gw, 0, 0, gw, gh)
        scaled.recycle()
        return FloatArray(px.size) { i ->
            val c = px[i]
            (0.2126f * Color.red(c) + 0.7152f * Color.green(c) + 0.0722f * Color.blue(c)) / 255f
        }
    }

    private fun computeSaliencyCenterX(bmp: Bitmap): Float {
        val gw = 32
        val gh = 24
        val grid = downsampleLumaGrid(bmp, gw, gh)
        var weightSum = 0.0
        var weightedX = 0.0
        for (y in 1 until gh - 1) {
            for (x in 1 until gw - 1) {
                val gx = abs(grid[y * gw + x + 1] - grid[y * gw + x - 1])
                val gy = abs(grid[(y + 1) * gw + x] - grid[(y - 1) * gw + x])
                val edge = (gx + gy).toDouble()
                weightSum += edge
                weightedX += edge * (x.toDouble() / gw)
            }
        }
        return if (weightSum > 1e-4) (weightedX / weightSum).toFloat().coerceIn(0.15f, 0.85f) else 0.5f
    }
}
