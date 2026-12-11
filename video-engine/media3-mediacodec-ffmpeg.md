# Media3, MediaCodec & FFmpeg Boundary Specification

## 1. Hybrid Media Engine Architecture

MOTIONIX routes media operations to the fastest, most battery-efficient, and license-compliant subsystem available on Android:

| Task | Primary Engine | Fallback / Native Companion |
| --- | --- | --- |
| **Video Decoding (Playback & Export)** | Hardware `MediaCodec` + `MediaExtractor` (orchestrated via Media3 concepts & custom pool) | Software decoder fallback (`OMX.google.*` / `c2.android.*`) only when hardware codec is unsupported |
| **Audio Extraction & PCM Decoding** | `MediaExtractor` + `MediaCodec` -> Float32 PCM ring buffer | LGPL-isolated native demuxer for unsupported containers (e.g., `.mkv`/`.flac` edge cases) |
| **Timeline Thumbnail Strip Extraction** | Dedicated low-priority background `MediaCodec` seeking I-frames / keyframes | Cached JPEG/WebP sprite sheets in `cacheDir` |
| **Proxy Media Transcoding** | Hardware `MediaCodec` pipeline transcoding `4K / 10-bit / Long-GOP` -> `720p Short-GOP` | Optional user-triggered or automatic threshold toggle |
| **Container Remuxing / GIF / Exotic Formats** | `androidx.media3:media3-muxer` / Android `MediaMuxer` | Isolated LGPL FFmpeg shared `.so` wrapper (zero GPL encoders) |

---

## 2. Hardware `MediaCodec` Decoder Pool

Android SoCs impose strict hardware decoder instance limits (often 4 concurrent 4K decoders or ~8–12 1080p decoders). Exceeding the limit throws `MediaCodec.CodecException` (`ERROR_INSUFFICIENT_RESOURCES`).

### Lookahead & Recycling Policy
1. **Active Window (`[playheadUs - 500ms, playheadUs + 2000ms]`):** Decoders are pre-warmed for clips entering within 2 seconds ahead of the playhead.
2. **LRU Eviction:** If total active decoders approach the probed SoC limit (or `MediaCodec` throws `INSUFFICIENT_RESOURCES`), the decoder furthest behind the playhead is cleanly flushed/released and its slot reused.
3. **Zero-Copy `SurfaceTexture` Binding:** Each active video decoder renders directly onto a GL `GL_TEXTURE_EXTERNAL_OES` texture owned by `:engine:render`, eliminating CPU `ByteBuffer` copies.

---

## 3. Reverse Playback & Long-GOP Strategy

Playing H.264/HEVC video in **reverse** natively requires decoding an entire GOP (30–250 frames) into memory per step. MOTIONIX handles this gracefully:
- Clips toggled to **Reverse** or high-bitrate 4K clips trigger automatic **GOP-friendly Reverse/Proxy cache generation** in the background (short intra-frame or 2-frame GOP chunks encoded via hardware `MediaCodec`), turning laggy reverse scrubbing into instant 60fps playback.

---

## 4. FFmpeg / Native Demuxer Isolation Contract

To strictly preserve MOTIONIX's **Apache-2.0** licensing integrity (see [`docs/licensing-and-compliance.md`](../docs/licensing-and-compliance.md)):
- All optional FFmpeg calls sit behind a minimal C interface (`motionix_demux_bridge.h`) loaded dynamically (`dlopen`) or linked strictly against LGPL-2.1 `.so` builds compiled without `--enable-gpl` or `--enable-nonfree`.
- Core playback, timeline editing, GPU shaders, and standard MP4/H.264/HEVC export operate **100% natively via Media3 / MediaCodec** with zero FFmpeg runtime requirement.
