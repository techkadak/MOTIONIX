package com.motionix.studio.engine.rendering

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import com.motionix.studio.core.common.AppError
import com.motionix.studio.core.common.AppResult
import com.motionix.studio.core.projectmodel.ExportPreset
import com.motionix.studio.core.projectmodel.Project
import com.motionix.studio.engine.audio.AudioDspProcessor
import com.motionix.studio.engine.audio.MultitrackAudioEngine
import com.motionix.studio.engine.timeline.TimelineOperations
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToLong

sealed interface ExportProgressState {
    data class Preparing(val stageLabel: String = "Preparing hardware encoder...") : ExportProgressState
    data class Rendering(val currentFrame: Int, val totalFrames: Int, val percent: Int) : ExportProgressState
    data class Muxing(val stageLabel: String = "Finalizing & validating MP4...") : ExportProgressState
    data class Completed(
        val outputUri: Uri,
        val displayPath: String,
        val fileSizeBytes: Long,
        val verifiedDurationMs: Long
    ) : ExportProgressState
    data class Failed(val error: AppError) : ExportProgressState
}

@Singleton
class VideoExportEngine @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioEngine: MultitrackAudioEngine
) {
    fun estimateOutputBytes(durationUs: Long, preset: ExportPreset): Long {
        val sec = (durationUs / 1_000_000.0).coerceAtLeast(1.0)
        return (((preset.videoBitrateBps + preset.audioBitrateBps).toDouble() * sec) / 8.0 * 1.15).roundToLong()
    }

    fun exportProjectMp4(
        project: Project,
        preset: ExportPreset,
        outputFileName: String
    ): Flow<ExportProgressState> = flow {
        emit(ExportProgressState.Preparing())
        val startUs = preset.rangeStartUs ?: 0L
        val endUs = (preset.rangeEndUs ?: project.totalDurationUs).coerceAtLeast(startUs + 200_000L)
        val totalDurUs = endUs - startUs

        // 1. Pre-flight storage check
        val availBytes = StatFs(context.filesDir.absolutePath).availableBytes
        val estBytes = estimateOutputBytes(totalDurUs, preset)
        if (availBytes < estBytes + 32L * 1024L * 1024L) {
            emit(
                ExportProgressState.Failed(
                    AppError.InsufficientSpace(
                        requiredBytes = estBytes,
                        availableBytes = availBytes,
                        message = "Not enough storage for export. Free at least ${(estBytes / (1024 * 1024)) + 32} MB."
                    )
                )
            )
            return@flow
        }

        val tempFile = File(context.cacheDir, "export_tmp_${System.currentTimeMillis()}.mp4")
        var videoEncoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var compositor: MotionixEglCompositor? = null

        try {
            val fps = preset.fps.coerceIn(15, 60)
            val w = (preset.width / 2) * 2
            val h = (preset.height / 2) * 2
            val totalFrames = ((totalDurUs / 1_000_000.0) * fps).toInt().coerceAtLeast(1)

            // 2. Render offline audio mix
            emit(ExportProgressState.Preparing("Mixing multitrack audio bus..."))
            val audioMix = audioEngine.renderProjectAudioMix(project, startUs, endUs)

            // 3. Configure hardware video encoder + EGL InputSurface
            val videoFormat = MediaFormat.createVideoFormat(preset.codecMime, w, h).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, preset.videoBitrateBps)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            videoEncoder = MediaCodec.createEncoderByType(preset.codecMime).apply {
                configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            }
            val inputSurface = videoEncoder.createInputSurface()
            videoEncoder.start()

            // 4. Configure AAC Audio Encoder & encode audio first so muxer knows audio format up front
            emit(ExportProgressState.Muxing("Encoding AAC audio track..."))
            val audioFormat = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC, AudioDspProcessor.SAMPLE_RATE, 2
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, preset.audioBitrateBps)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16384)
            }
            audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(audioFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }
            var capturedAudioFormat: MediaFormat? = null
            val pendingAudioSamples = encodeStereoAudioToAac(audioEncoder, audioMix.left, audioMix.right) { fmt ->
                capturedAudioFormat = fmt
            }

            val activeMuxer = MediaMuxer(tempFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = activeMuxer
            var videoTrackIdx = -1
            val audioTrackIdx = capturedAudioFormat?.let { activeMuxer.addTrack(it) } ?: -1
            var muxerStarted = false

            compositor = MotionixEglCompositor(context).apply {
                initializeEgl(inputSurface, w, h, recordable = true)
            }

            val vInfo = MediaCodec.BufferInfo()
            val frameStepUs = (1_000_000.0 / fps).roundToLong()

            // 5. Render video frames deterministically via EGL -> MediaCodec InputSurface (streamed to disk)
            for (frameIdx in 0 until totalFrames) {
                currentCoroutineContext().ensureActive()
                val ptsUs = startUs + frameIdx * frameStepUs
                val plan = TimelineOperations.evaluateRenderFramePlan(project, ptsUs)
                compositor.renderFrame(project, plan, presentationTimeNs = frameIdx * frameStepUs * 1_000L)

                val emitted = drainVideoEncoder(videoEncoder, vInfo, activeMuxer, endOfStream = false) { newFormat ->
                    if (videoTrackIdx < 0) {
                        videoTrackIdx = activeMuxer.addTrack(newFormat)
                        if (!muxerStarted) {
                            activeMuxer.start(); muxerStarted = true
                        }
                    }
                }
                if (videoTrackIdx >= 0 && muxerStarted) {
                    emitted.forEach { (buf, info) -> activeMuxer.writeSampleData(videoTrackIdx, buf, info) }
                }

                if (frameIdx % 2 == 0 || frameIdx == totalFrames - 1) {
                    val pct = (((frameIdx + 1) * 90f) / totalFrames).toInt().coerceIn(0, 90)
                    emit(ExportProgressState.Rendering(frameIdx + 1, totalFrames, pct))
                }
            }

            // Signal video EOS and flush remaining encoded video packets
            videoEncoder.signalEndOfInputStream()
            drainEncoderCollect(videoEncoder, vInfo, waitEos = true, onFormat = { fmt ->
                if (videoTrackIdx < 0) {
                    videoTrackIdx = activeMuxer.addTrack(fmt)
                    if (!muxerStarted) {
                        activeMuxer.start(); muxerStarted = true
                    }
                }
            }, onSample = { bytes, info ->
                if (videoTrackIdx >= 0 && muxerStarted) {
                    activeMuxer.writeSampleData(videoTrackIdx, ByteBuffer.wrap(bytes), copyBufferInfo(info))
                }
            })

            // 6. Write AAC audio packets cleanly into muxed MP4
            if (!muxerStarted) {
                activeMuxer.start()
                muxerStarted = true
            }
            if (audioTrackIdx >= 0) {
                for ((bytes, info) in pendingAudioSamples) {
                    activeMuxer.writeSampleData(audioTrackIdx, ByteBuffer.wrap(bytes), info)
                }
            }

            activeMuxer.stop()
            activeMuxer.release(); muxer = null

            // 7. Validate exported MP4 with MediaMetadataRetriever before reporting 100%
            emit(ExportProgressState.Muxing("Validating output playable stream..."))
            val verifiedDurMs = validateOutputMp4(tempFile)
            if (tempFile.length() <= 1024L || verifiedDurMs <= 0L) {
                emit(ExportProgressState.Failed(AppError.CodecUnsupported("Exported file failed validation check")))
                return@flow
            }

            val publishedUri = publishVideoToMediaStore(tempFile, outputFileName)
            emit(
                ExportProgressState.Completed(
                    outputUri = publishedUri,
                    displayPath = "Movies/MOTIONIX/$outputFileName",
                    fileSizeBytes = tempFile.length(),
                    verifiedDurationMs = verifiedDurMs
                )
            )
        } catch (t: Throwable) {
            emit(ExportProgressState.Failed(AppError.Unknown("Export failed: ${t.message}", t)))
        } finally {
            runCatching { compositor?.release() }
            runCatching { videoEncoder?.stop(); videoEncoder?.release() }
            runCatching { audioEncoder?.stop(); audioEncoder?.release() }
            runCatching { muxer?.release() }
            tempFile.delete()
        }
    }.flowOn(Dispatchers.IO)

    fun exportPhotoStill(bitmap: Bitmap, fileName: String, asPng: Boolean): AppResult<Uri> {
        return try {
            val resolver = context.contentResolver
            val mime = if (asPng) "image/png" else "image/jpeg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MOTIONIX")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: return AppResult.Error(AppError.Storage("Could not create Gallery image entry"))
            resolver.openOutputStream(uri)?.use { out ->
                val fmt = if (asPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
                bitmap.compress(fmt, 95, out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            AppResult.Success(uri)
        } catch (t: Throwable) {
            AppResult.Error(AppError.Storage("Photo export failed: ${t.message}"))
        }
    }

    private fun drainVideoEncoder(
        encoder: MediaCodec,
        info: MediaCodec.BufferInfo,
        muxer: MediaMuxer,
        endOfStream: Boolean,
        onFormat: (MediaFormat) -> Unit
    ): List<Pair<ByteBuffer, MediaCodec.BufferInfo>> {
        val out = mutableListOf<Pair<ByteBuffer, MediaCodec.BufferInfo>>()
        while (true) {
            val idx = encoder.dequeueOutputBuffer(info, if (endOfStream) 5_000 else 0)
            if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) break
            if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                onFormat(encoder.outputFormat)
            } else if (idx >= 0) {
                val buf = encoder.getOutputBuffer(idx)
                if (buf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    val copy = ByteBuffer.allocate(info.size)
                    buf.position(info.offset)
                    buf.limit(info.offset + info.size)
                    copy.put(buf)
                    copy.flip()
                    out.add(copy to copyBufferInfo(info))
                }
                encoder.releaseOutputBuffer(idx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
        }
        return out
    }

    private fun drainEncoderCollect(
        encoder: MediaCodec,
        info: MediaCodec.BufferInfo,
        waitEos: Boolean,
        onFormat: (MediaFormat) -> Unit,
        onSample: (ByteArray, MediaCodec.BufferInfo) -> Unit
    ) {
        var loops = 0
        while (loops < 4000) {
            loops++
            val idx = encoder.dequeueOutputBuffer(info, if (waitEos) 10_000 else 0)
            if (idx == MediaCodec.INFO_TRY_AGAIN_LATER) {
                if (!waitEos) break else continue
            } else if (idx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                onFormat(encoder.outputFormat)
            } else if (idx >= 0) {
                val buf = encoder.getOutputBuffer(idx)
                if (buf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    val bytes = ByteArray(info.size)
                    buf.position(info.offset)
                    buf.limit(info.offset + info.size)
                    buf.get(bytes)
                    onSample(bytes, info)
                }
                encoder.releaseOutputBuffer(idx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
            }
        }
    }

    private fun encodeStereoAudioToAac(
        encoder: MediaCodec,
        left: FloatArray,
        right: FloatArray,
        onFormat: (MediaFormat) -> Unit
    ): List<Pair<ByteArray, MediaCodec.BufferInfo>> {
        val samplesOut = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
        val totalSamples = left.size
        var cursor = 0
        val chunkSamples = 1024
        val info = MediaCodec.BufferInfo()
        var inDone = false
        var outDone = false

        while (!outDone) {
            if (!inDone) {
                val inIdx = encoder.dequeueInputBuffer(5_000)
                if (inIdx >= 0) {
                    val buf = encoder.getInputBuffer(inIdx)!!
                    buf.clear()
                    if (cursor >= totalSamples) {
                        encoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                        inDone = true
                    } else {
                        val n = minOf(chunkSamples, totalSamples - cursor)
                        val ptsUs = (cursor.toLong() * 1_000_000L) / AudioDspProcessor.SAMPLE_RATE
                        val bb = ByteBuffer.allocate(n * 4).order(ByteOrder.LITTLE_ENDIAN)
                        for (i in 0 until n) {
                            bb.putShort((left[cursor + i].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                            bb.putShort((right[cursor + i].coerceIn(-1f, 1f) * 32767f).toInt().toShort())
                        }
                        buf.put(bb.array())
                        encoder.queueInputBuffer(inIdx, 0, n * 4, ptsUs, 0)
                        cursor += n
                    }
                }
            }
            val outIdx = encoder.dequeueOutputBuffer(info, 5_000)
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                onFormat(encoder.outputFormat)
            } else if (outIdx >= 0) {
                val outBuf = encoder.getOutputBuffer(outIdx)
                if (outBuf != null && info.size > 0 && (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                    val bytes = ByteArray(info.size)
                    outBuf.position(info.offset)
                    outBuf.limit(info.offset + info.size)
                    outBuf.get(bytes)
                    samplesOut.add(bytes to copyBufferInfo(info))
                }
                encoder.releaseOutputBuffer(outIdx, false)
                if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outDone = true
            }
        }
        return samplesOut
    }

    private fun validateOutputMp4(file: File): Long {
        val mmr = MediaMetadataRetriever()
        return try {
            mmr.setDataSource(file.absolutePath)
            mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Throwable) {
            0L
        } finally {
            runCatching { mmr.release() }
        }
    }

    private fun publishVideoToMediaStore(srcFile: File, displayName: String): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MOTIONIX")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return Uri.fromFile(srcFile)
        resolver.openOutputStream(uri)?.use { out ->
            srcFile.inputStream().use { it.copyTo(out) }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }

    private fun copyBufferInfo(src: MediaCodec.BufferInfo): MediaCodec.BufferInfo {
        return MediaCodec.BufferInfo().apply {
            set(0, src.size, src.presentationTimeUs, src.flags)
        }
    }
}
