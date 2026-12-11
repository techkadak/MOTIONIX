package com.motionix.studio.engine.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaRecorder
import android.net.Uri
import com.motionix.studio.core.projectmodel.AnimatableProperty
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.Project
import com.motionix.studio.core.projectmodel.TrackType
import com.motionix.studio.engine.timeline.KeyframeEvaluator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class AudioMixBuffer(
    val left: FloatArray,
    val right: FloatArray,
    val peakLeft: Float,
    val peakRight: Float
)

@Singleton
class MultitrackAudioEngine @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _masterLevel = MutableStateFlow(0f to 0f)
    val masterLevel: StateFlow<Pair<Float, Float>> = _masterLevel.asStateFlow()

    private val _voiceoverInputLevel = MutableStateFlow(0f)
    val voiceoverInputLevel: StateFlow<Float> = _voiceoverInputLevel.asStateFlow()

    /**
     * Decodes a clip's audio track into 48kHz stereo float PCM arrays (bounded safely for mobile RAM).
     */
    fun decodeClipPcmStereo(uriString: String, maxDurationUs: Long = 180_000_000L): Pair<FloatArray, FloatArray>? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") extractor.setDataSource(uri.path ?: "")
            else extractor.setDataSource(context, uri, null)

            var audioIdx = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                if ((f.getString(MediaFormat.KEY_MIME) ?: "").startsWith("audio/")) {
                    audioIdx = i; format = f; break
                }
            }
            if (audioIdx < 0 || format == null) return null
            extractor.selectTrack(audioIdx)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val srcRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val leftList = ArrayList<Float>(srcRate * 4)
            val rightList = ArrayList<Float>(srcRate * 4)
            val info = MediaCodec.BufferInfo()
            var inDone = false
            var outDone = false
            val maxSamples = ((maxDurationUs / 1_000_000.0) * srcRate).toInt()

            while (!outDone && leftList.size < maxSamples) {
                if (!inDone) {
                    val inIdx = codec.dequeueInputBuffer(5_000)
                    if (inIdx >= 0) {
                        val buf = codec.getInputBuffer(inIdx)!!
                        val sz = extractor.readSampleData(buf, 0)
                        if (sz < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sz, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outIdx = codec.dequeueOutputBuffer(info, 5_000)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        var i = 0
                        while (i + srcChannels - 1 < sb.remaining() && leftList.size < maxSamples) {
                            val l = sb.get(i) / 32768f
                            val r = if (srcChannels >= 2) sb.get(i + 1) / 32768f else l
                            leftList.add(l)
                            rightList.add(r)
                            i += srcChannels
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
                }
            }

            val rawL = leftList.toFloatArray()
            val rawR = rightList.toFloatArray()
            if (srcRate == AudioDspProcessor.SAMPLE_RATE) {
                rawL to rawR
            } else {
                resampleLinear(rawL, srcRate, AudioDspProcessor.SAMPLE_RATE) to
                    resampleLinear(rawR, srcRate, AudioDspProcessor.SAMPLE_RATE)
            }
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { extractor.release() }
        }
    }

    /**
     * Renders full offline project audio mix at 48kHz stereo float32 with fades, keyframes, EQ,
     * compressor/limiter, sidechain auto-ducking, and reverb/delay parity.
     */
    suspend fun renderProjectAudioMix(
        project: Project,
        startUs: Long = 0L,
        endUs: Long = project.totalDurationUs
    ): AudioMixBuffer = withContext(Dispatchers.IO) {
        val durUs = (endUs - startUs).coerceAtLeast(100_000L)
        val totalSamples = ((durUs / 1_000_000.0) * AudioDspProcessor.SAMPLE_RATE).toInt().coerceAtLeast(1)
        val masterL = FloatArray(totalSamples)
        val masterR = FloatArray(totalSamples)
        val dialogueEnvelope = FloatArray(totalSamples)

        val anySolo = project.tracks.any { it.isSolo }
        val pcmCache = HashMap<String, Pair<FloatArray, FloatArray>>()

        // Pass 1: Collect trigger energy (Voiceover / Dialogue) for sidechain Auto-Ducking
        val activeClips = mutableListOf<Triple<com.motionix.studio.core.projectmodel.Track, Clip, Pair<FloatArray, FloatArray>>>()
        for (track in project.tracks) {
            if (track.isMuted || (anySolo && !track.isSolo)) continue
            for (clip in track.clips) {
                if (clip.audioSpec.muted) continue
                val uri = clip.sourceUriSnapshot ?: clip.assetId?.let { project.assets[it]?.uriString } ?: continue
                val cached = pcmCache[uri]
                val pcm = if (cached != null) cached else {
                    val decoded = decodeClipPcmStereo(uri) ?: continue
                    pcmCache[uri] = decoded
                    decoded
                }
                activeClips.add(Triple(track, clip, pcm))

                if (track.type == TrackType.AUDIO_VOICEOVER || clip.audioSpec.automation.duckingTrigger) {
                    val clipStartIdx = (((clip.timelineStartUs - startUs).coerceAtLeast(0L) / 1_000_000.0) * AudioDspProcessor.SAMPLE_RATE).toInt()
                    val clipLenSamples = ((clip.timelineDurationUs / 1_000_000.0) * AudioDspProcessor.SAMPLE_RATE).toInt()
                    val srcOffsetSamples = ((clip.sourceInUs / 1_000_000.0) * AudioDspProcessor.SAMPLE_RATE).toInt()
                    for (s in 0 until clipLenSamples) {
                        val dst = clipStartIdx + s
                        val src = srcOffsetSamples + s
                        if (dst in dialogueEnvelope.indices && src in pcm.first.indices) {
                            dialogueEnvelope[dst] = max(dialogueEnvelope[dst], abs(pcm.first[src]))
                        }
                    }
                }
            }
        }

        // Smooth dialogue ducking envelope
        var envFollow = 0f
        for (i in dialogueEnvelope.indices) {
            val target = dialogueEnvelope[i]
            envFollow = if (target > envFollow) envFollow * 0.96f + target * 0.04f else envFollow * 0.9992f
            dialogueEnvelope[i] = envFollow
        }

        // Pass 2: Mix each clip through its DSP rack into master bus
        for ((track, clip, pcm) in activeClips) {
            val clipLenSamples = ((clip.timelineDurationUs / 1_000_000.0) * AudioDspProcessor.SAMPLE_RATE).toInt().coerceAtLeast(1)
            val clipL = FloatArray(clipLenSamples)
            val clipR = FloatArray(clipLenSamples)
            val srcStartSample = ((clip.sourceInUs / 1_000_000.0) * AudioDspProcessor.SAMPLE_RATE).toInt()
            val speed = clip.speedConfig.constantSpeed.coerceIn(0.25f, 4.0f)

            for (s in 0 until clipLenSamples) {
                val srcPos = srcStartSample + (s * speed).toInt()
                if (srcPos in pcm.first.indices) {
                    clipL[s] = pcm.first[srcPos]
                    clipR[s] = pcm.second[srcPos]
                }
            }

            if (clip.audioSpec.automation.noiseReduction > 0.01f) {
                AudioDspProcessor.applySpectralNoiseGate(clipL, clip.audioSpec.automation.noiseReduction)
                AudioDspProcessor.applySpectralNoiseGate(clipR, clip.audioSpec.automation.noiseReduction)
            }
            AudioDspProcessor.applyEqStack(clipL, clipR, clip.audioSpec.automation.eqBands)
            AudioDspProcessor.applyReverbAndDelay(clipL, clipR, clip.audioSpec.automation)

            val clipStartIdx = (((clip.timelineStartUs - startUs) / 1_000_000.0) * AudioDspProcessor.SAMPLE_RATE).toInt()
            for (s in 0 until clipLenSamples) {
                val dst = clipStartIdx + s
                if (dst !in masterL.indices) continue
                val localUs = (s.toLong() * 1_000_000L) / AudioDspProcessor.SAMPLE_RATE
                val fadeGain = AudioDspProcessor.computeFadeGain(
                    localUs, clip.timelineDurationUs, clip.audioSpec.fadeInUs, clip.audioSpec.fadeOutUs
                )
                val kfVol = KeyframeEvaluator.evaluateProperty(
                    clip.keyframeTracks, AnimatableProperty.AUDIO_VOLUME, localUs, clip.audioSpec.volume
                )
                val kfPan = KeyframeEvaluator.evaluateProperty(
                    clip.keyframeTracks, AnimatableProperty.AUDIO_PAN, localUs, clip.audioSpec.pan
                )
                val (panL, panR) = AudioDspProcessor.computePanGains(kfPan)
                val duckGain = if (clip.audioSpec.automation.duckingTarget && dialogueEnvelope[dst] > 0.03f) {
                    0.32f
                } else 1f

                val totalGain = track.volume * kfVol * fadeGain * duckGain
                masterL[dst] += clipL[s] * totalGain * panL
                masterR[dst] += clipR[s] * totalGain * panR
            }
        }

        // Master bus soft-knee brickwall limiter
        val limiter = AudioDspProcessor.StereoCompressorLimiter()
        limiter.processBuffer(masterL, masterR, com.motionix.studio.core.projectmodel.CompressorSpec(enabled = false))

        var pkL = 0f
        var pkR = 0f
        for (i in masterL.indices) {
            pkL = max(pkL, abs(masterL[i]))
            pkR = max(pkR, abs(masterR[i]))
        }
        _masterLevel.value = pkL to pkR
        AudioMixBuffer(masterL, masterR, pkL, pkR)
    }

    fun playPcmBufferPreview(mix: AudioMixBuffer): AudioTrack {
        val interleaved = ShortArray(mix.left.size * 2)
        for (i in mix.left.indices) {
            interleaved[i * 2] = (mix.left[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
            interleaved[i * 2 + 1] = (mix.right[i].coerceIn(-1f, 1f) * 32767f).toInt().toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(AudioDspProcessor.SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .build()
            )
            .setBufferSizeInBytes(max(4096, interleaved.size * 2))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(interleaved, 0, interleaved.size)
        track.play()
        return track
    }

    /**
     * Records live microphone voiceover into an offline 48kHz mono WAV file in app-private storage.
     */
    @SuppressLint("MissingPermission")
    suspend fun recordVoiceoverWav(
        projectId: String,
        isRecordingProvider: () -> Boolean
    ): File? = withContext(Dispatchers.IO) {
        val minBuf = AudioRecord.getMinBufferSize(
            AudioDspProcessor.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4096)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            AudioDspProcessor.SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf * 2
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { recorder.release() }
            return@withContext null
        }

        val dir = File(context.filesDir, "voiceovers/$projectId").apply { mkdirs() }
        val outFile = File(dir, "vo_${System.currentTimeMillis()}.wav")
        val pcmBytes = ByteArrayOutputStream()
        val buf = ShortArray(1024)

        try {
            recorder.startRecording()
            while (isActive && isRecordingProvider()) {
                val read = recorder.read(buf, 0, buf.size)
                if (read > 0) {
                    var peak = 0f
                    val bb = ByteBuffer.allocate(read * 2).order(ByteOrder.LITTLE_ENDIAN)
                    for (i in 0 until read) {
                        val s = buf[i]
                        bb.putShort(s)
                        peak = max(peak, abs(s.toInt()) / 32768f)
                    }
                    _voiceoverInputLevel.value = peak
                    pcmBytes.write(bb.array())
                }
            }
            recorder.stop()
            val raw = pcmBytes.toByteArray()
            if (raw.isEmpty()) return@withContext null
            writeWavFile(outFile, raw, AudioDspProcessor.SAMPLE_RATE, 1)
            outFile
        } catch (_: Throwable) {
            null
        } finally {
            _voiceoverInputLevel.value = 0f
            runCatching { recorder.release() }
        }
    }

    private fun writeWavFile(file: File, pcmData: ByteArray, sampleRate: Int, channels: Int) {
        val byteRate = sampleRate * channels * 2
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(36 + pcmData.size)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16)
        header.putShort(1.toShort())
        header.putShort(channels.toShort())
        header.putInt(sampleRate)
        header.putInt(byteRate)
        header.putShort((channels * 2).toShort())
        header.putShort(16.toShort())
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(pcmData.size)
        FileOutputStream(file).use { fos ->
            fos.write(header.array())
            fos.write(pcmData)
        }
    }

    private fun resampleLinear(input: FloatArray, srcRate: Int, dstRate: Int): FloatArray {
        if (input.isEmpty() || srcRate <= 0 || srcRate == dstRate) return input
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val outLen = (input.size / ratio).toInt().coerceAtLeast(1)
        val out = FloatArray(outLen)
        for (i in 0 until outLen) {
            val pos = i * ratio
            val i0 = pos.toInt().coerceIn(0, input.lastIndex)
            val i1 = (i0 + 1).coerceAtMost(input.lastIndex)
            val frac = (pos - i0).toFloat()
            out[i] = input[i0] * (1f - frac) + input[i1] * frac
        }
        return out
    }
}
