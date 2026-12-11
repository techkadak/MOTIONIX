package com.motionix.studio.engine.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.motionix.studio.core.common.AppError
import com.motionix.studio.core.common.AppResult
import com.motionix.studio.core.projectmodel.MediaAsset
import com.motionix.studio.core.projectmodel.MediaType
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class EncoderCapability(
    val mimeType: String,
    val codecName: String,
    val isHardwareAccelerated: Boolean,
    val maxWidth: Int,
    val maxHeight: Int,
    val supports1080p60: Boolean,
    val supports4k30: Boolean,
    val supports4k60: Boolean,
    val supports10BitHdr: Boolean
)

data class HardwareCapabilityReport(
    val androidApi: Int,
    val deviceModel: String,
    val encoders: List<EncoderCapability>,
    val supportsH264Hardware: Boolean,
    val supportsHevcHardware: Boolean,
    val supportsAv1Hardware: Boolean,
    val supports4k30: Boolean,
    val supports4k60: Boolean,
    val supportsHdr10: Boolean,
    val maxSafeConcurrentDecoders: Int
)

object DeviceCodecProber {
    fun probe(): HardwareCapabilityReport {
        val list = MediaCodecList(MediaCodecList.REGULAR_CODECS)
        val encoders = mutableListOf<EncoderCapability>()
        val targetMimes = listOf(MediaFormat.MIMETYPE_VIDEO_AVC, MediaFormat.MIMETYPE_VIDEO_HEVC, "video/av01")

        var hardwareDecoderCount = 0
        for (info in list.codecInfos) {
            val isHw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                info.isHardwareAccelerated && !info.isSoftwareOnly
            } else {
                !info.name.startsWith("OMX.google.", ignoreCase = true) &&
                    !info.name.startsWith("c2.android.", ignoreCase = true)
            }
            if (!info.isEncoder && isHw) hardwareDecoderCount++
            if (!info.isEncoder) continue

            for (mime in info.supportedTypes) {
                if (mime.lowercase() !in targetMimes) continue
                val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull() ?: continue
                val vCaps = caps.videoCapabilities ?: continue
                val maxW = vCaps.supportedWidths.upper
                val maxH = vCaps.supportedHeights.upper
                val s1080_60 = runCatching { vCaps.areSizeAndRateSupported(1920, 1080, 60.0) }.getOrDefault(false)
                val s4k_30 = runCatching { vCaps.areSizeAndRateSupported(3840, 2160, 30.0) }.getOrDefault(false)
                val s4k_60 = runCatching { vCaps.areSizeAndRateSupported(3840, 2160, 60.0) }.getOrDefault(false)
                val hdr10 = mime.equals(MediaFormat.MIMETYPE_VIDEO_HEVC, true) &&
                    caps.profileLevels.any {
                        it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10 ||
                            it.profile == MediaCodecInfo.CodecProfileLevel.HEVCProfileMain10HDR10
                    }

                encoders.add(
                    EncoderCapability(
                        mimeType = mime.lowercase(),
                        codecName = info.name,
                        isHardwareAccelerated = isHw,
                        maxWidth = maxW,
                        maxHeight = maxH,
                        supports1080p60 = s1080_60,
                        supports4k30 = s4k_30,
                        supports4k60 = s4k_60,
                        supports10BitHdr = hdr10
                    )
                )
            }
        }

        val hwEnc = encoders.filter { it.isHardwareAccelerated }
        return HardwareCapabilityReport(
            androidApi = Build.VERSION.SDK_INT,
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
            encoders = encoders,
            supportsH264Hardware = hwEnc.any { it.mimeType == MediaFormat.MIMETYPE_VIDEO_AVC },
            supportsHevcHardware = hwEnc.any { it.mimeType == MediaFormat.MIMETYPE_VIDEO_HEVC },
            supportsAv1Hardware = hwEnc.any { it.mimeType == "video/av01" },
            supports4k30 = encoders.any { it.supports4k30 },
            supports4k60 = encoders.any { it.supports4k60 },
            supportsHdr10 = hwEnc.any { it.supports10BitHdr },
            maxSafeConcurrentDecoders = hardwareDecoderCount.coerceIn(3, 8)
        )
    }
}

@Singleton
class MediaProbeRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun isUriAccessible(uriString: String): Boolean {
        return runCatching {
            val uri = Uri.parse(uriString)
            if (uri.scheme == "file") {
                File(uri.path ?: "").exists()
            } else {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
            }
        }.getOrDefault(false)
    }

    suspend fun probeMedia(uri: Uri, forcedType: MediaType? = null): AppResult<MediaAsset> = withContext(Dispatchers.IO) {
        try {
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment ?: "Media_${System.currentTimeMillis()}"
            var sizeBytes = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) cursor.getString(nameIdx)?.let { displayName = it }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
            if (uri.scheme == "file") {
                val f = File(uri.path ?: "")
                displayName = f.name
                sizeBytes = f.length()
            }

            val mime = resolver.getType(uri) ?: guessMimeFromName(displayName)
            val resolvedType = forcedType ?: when {
                mime.startsWith("video/") -> MediaType.VIDEO
                mime.startsWith("audio/") -> MediaType.AUDIO
                mime.startsWith("image/") -> MediaType.IMAGE
                displayName.endsWith(".cube", true) -> MediaType.LUT
                displayName.endsWith(".ttf", true) || displayName.endsWith(".otf", true) -> MediaType.FONT
                else -> MediaType.VIDEO
            }

            if (resolvedType == MediaType.IMAGE) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
                if (opts.outWidth <= 0 || opts.outHeight <= 0) {
                    return@withContext AppResult.Error(AppError.CodecUnsupported("Unsupported or unreadable image format"))
                }
                return@withContext AppResult.Success(
                    MediaAsset(
                        id = "asset_${UUID.randomUUID().toString().take(8)}",
                        uriString = uri.toString(),
                        displayName = displayName,
                        mediaType = MediaType.IMAGE,
                        mimeType = mime,
                        durationUs = 4_000_000L,
                        width = opts.outWidth,
                        height = opts.outHeight,
                        fileSizeBytes = sizeBytes
                    )
                )
            }

            val retriever = MediaMetadataRetriever()
            var width = 0
            var height = 0
            var rotation = 0
            var durationUs = 0L
            var fps = 30.0
            var audioChannels = 0
            var sampleRate = 48_000

            try {
                if (uri.scheme == "file") retriever.setDataSource(uri.path)
                else retriever.setDataSource(context, uri)

                val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                durationUs = durMs * 1_000L
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                rotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                val rawFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)?.toDoubleOrNull()
                if (rawFps != null && rawFps > 1.0) fps = rawFps
            } finally {
                runCatching { retriever.release() }
            }

            // Refine FPS and audio channel count with MediaExtractor
            val extractor = MediaExtractor()
            try {
                if (uri.scheme == "file") extractor.setDataSource(uri.path ?: "")
                else extractor.setDataSource(context, uri, null)

                for (i in 0 until extractor.trackCount) {
                    val fmt = extractor.getTrackFormat(i)
                    val trackMime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
                    if (trackMime.startsWith("video/")) {
                        if (fmt.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                            fps = runCatching { fmt.getInteger(MediaFormat.KEY_FRAME_RATE).toDouble() }
                                .getOrElse { runCatching { fmt.getFloat(MediaFormat.KEY_FRAME_RATE).toDouble() }.getOrDefault(fps) }
                        }
                        if (width == 0 && fmt.containsKey(MediaFormat.KEY_WIDTH)) width = fmt.getInteger(MediaFormat.KEY_WIDTH)
                        if (height == 0 && fmt.containsKey(MediaFormat.KEY_HEIGHT)) height = fmt.getInteger(MediaFormat.KEY_HEIGHT)
                        if (durationUs == 0L && fmt.containsKey(MediaFormat.KEY_DURATION)) durationUs = fmt.getLong(MediaFormat.KEY_DURATION)
                    } else if (trackMime.startsWith("audio/")) {
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) audioChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) sampleRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        if (durationUs == 0L && fmt.containsKey(MediaFormat.KEY_DURATION)) durationUs = fmt.getLong(MediaFormat.KEY_DURATION)
                    }
                }
            } finally {
                runCatching { extractor.release() }
            }

            if (durationUs <= 0L) {
                return@withContext AppResult.Error(AppError.CodecUnsupported("Unsupported or empty media file: $displayName"))
            }

            // Normalize rotated dimensions (portrait phone footage)
            val normW = if (rotation == 90 || rotation == 270) height else width
            val normH = if (rotation == 90 || rotation == 270) width else height

            AppResult.Success(
                MediaAsset(
                    id = "asset_${UUID.randomUUID().toString().take(8)}",
                    uriString = uri.toString(),
                    displayName = displayName,
                    mediaType = resolvedType,
                    mimeType = mime,
                    durationUs = durationUs,
                    width = normW,
                    height = normH,
                    fps = fps.coerceIn(1.0, 240.0),
                    rotationDeg = rotation,
                    audioChannels = audioChannels,
                    sampleRateHz = sampleRate,
                    fileSizeBytes = sizeBytes
                )
            )
        } catch (t: Throwable) {
            AppResult.Error(AppError.CodecUnsupported("Media probe failed: ${t.message}"))
        }
    }

    suspend fun extractThumbnailStrip(
        asset: MediaAsset,
        count: Int = 8
    ): List<String> = withContext(Dispatchers.IO) {
        if (asset.mediaType == MediaType.AUDIO) return@withContext emptyList()
        val dir = File(context.cacheDir, "thumbs/${asset.id}").apply { mkdirs() }
        val existing = dir.listFiles()?.sortedBy { it.name }?.map { it.absolutePath }.orEmpty()
        if (existing.size >= count) return@withContext existing

        val uri = Uri.parse(asset.uriString)
        if (asset.mediaType == MediaType.IMAGE) {
            val out = File(dir, "thumb_00.jpg")
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        val scaled = Bitmap.createScaledBitmap(bmp, 160, max(90, (160f * bmp.height / max(1, bmp.width)).toInt()), true)
                        FileOutputStream(out).use { scaled.compress(Bitmap.CompressFormat.JPEG, 78, it) }
                        scaled.recycle()
                        bmp.recycle()
                    }
                }
            }
            return@withContext if (out.exists()) listOf(out.absolutePath) else emptyList()
        }

        val paths = mutableListOf<String>()
        val retriever = MediaMetadataRetriever()
        try {
            if (uri.scheme == "file") retriever.setDataSource(uri.path)
            else retriever.setDataSource(context, uri)
            val dur = asset.durationUs.coerceAtLeast(1_000_000L)
            for (i in 0 until count) {
                val timeUs = (dur * i) / count.coerceAtLeast(1)
                val outFile = File(dir, "thumb_%02d.jpg".format(i))
                val frame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 180, 180)
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                if (frame != null) {
                    FileOutputStream(outFile).use { frame.compress(Bitmap.CompressFormat.JPEG, 76, it) }
                    frame.recycle()
                    paths.add(outFile.absolutePath)
                }
            }
        } catch (_: Throwable) {
        } finally {
            runCatching { retriever.release() }
        }
        paths
    }

    /**
     * Extracts normalized waveform peaks [0f..1f] using hardware MediaCodec audio decode.
     */
    suspend fun extractAudioWaveformPeaks(
        asset: MediaAsset,
        targetBuckets: Int = 180
    ): FloatArray = withContext(Dispatchers.IO) {
        val peakFile = File(context.cacheDir, "thumbs/${asset.id}_peaks.bin")
        if (peakFile.exists()) {
            runCatching {
                val bytes = peakFile.readBytes()
                val floats = FloatArray(bytes.size / 4)
                ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer().get(floats)
                if (floats.isNotEmpty()) return@withContext floats
            }
        }

        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        val bucketMax = FloatArray(targetBuckets) { 0.05f }
        try {
            val uri = Uri.parse(asset.uriString)
            if (uri.scheme == "file") extractor.setDataSource(uri.path ?: "")
            else extractor.setDataSource(context, uri, null)

            var audioTrackIndex = -1
            var audioFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val m = f.getString(MediaFormat.KEY_MIME) ?: ""
                if (m.startsWith("audio/")) {
                    audioTrackIndex = i
                    audioFormat = f
                    break
                }
            }
            if (audioTrackIndex < 0 || audioFormat == null) return@withContext bucketMax
            extractor.selectTrack(audioTrackIndex)
            val mime = audioFormat.getString(MediaFormat.KEY_MIME)!!
            decoder = MediaCodec.createDecoderByType(mime)
            decoder.configure(audioFormat, null, null, 0)
            decoder.start()

            val totalDurUs = asset.durationUs.coerceAtLeast(1_000_000L)
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var framesProcessed = 0

            while (!outputDone && framesProcessed < 20_000) {
                if (!inputDone) {
                    val inIdx = decoder.dequeueInputBuffer(5_000)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(buf, 0)
                        if (sampleSize < 0) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = decoder.dequeueOutputBuffer(info, 5_000)
                if (outIdx >= 0) {
                    val outBuf = decoder.getOutputBuffer(outIdx)
                    if (outBuf != null && info.size > 0) {
                        val bucketIdx = ((info.presentationTimeUs.coerceAtLeast(0L) * targetBuckets) / totalDurUs)
                            .toInt().coerceIn(0, targetBuckets - 1)
                        outBuf.position(info.offset)
                        outBuf.limit(info.offset + info.size)
                        val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                        var peak = 0f
                        val stride = max(1, shortBuf.remaining() / 24)
                        var idx = 0
                        while (idx < shortBuf.remaining()) {
                            val v = abs(shortBuf.get(idx).toInt()) / 32768f
                            if (v > peak) peak = v
                            idx += stride
                        }
                        bucketMax[bucketIdx] = max(bucketMax[bucketIdx], min(1f, peak))
                    }
                    decoder.releaseOutputBuffer(outIdx, false)
                    framesProcessed++
                    if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    framesProcessed++
                }
            }

            peakFile.parentFile?.mkdirs()
            val bb = ByteBuffer.allocate(bucketMax.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            bb.asFloatBuffer().put(bucketMax)
            peakFile.writeBytes(bb.array())
        } catch (_: Throwable) {
        } finally {
            runCatching { decoder?.stop(); decoder?.release() }
            runCatching { extractor.release() }
        }
        bucketMax
    }

    private fun guessMimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a", "aac" -> "audio/mp4"
            "flac" -> "audio/flac"
            "ogg", "opus" -> "audio/ogg"
            else -> "application/octet-stream"
        }
    }
}
