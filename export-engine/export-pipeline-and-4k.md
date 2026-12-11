# Export Pipeline & 4K Hardware Encoding Specification

## 1. Hardware Capability Probing (`MediaCodecList`)

Android devices vary widely in maximum encode resolution, framerate, color depth, and codec availability. Before displaying export options, `:engine:export` probes `MediaCodecList(MediaCodecList.REGULAR_CODECS)`:

| Export Profile | Probed Capability Criteria | Fallback Behavior |
| --- | --- | --- |
| **4K UHD (`3840x2160` @ `24/30/60fps`)** | Hardware AVC or HEVC encoder (`!isSoftwareOnly`) supporting `3840x2160` and target `fps` via `VideoCapabilities.areSizeAndRateSupported(3840, 2160, fps)` | Clearly badges unsupported caps (e.g., max `4K 30fps` or `1080p 60fps`) and disables impossible combinations cleanly |
| **10-bit HDR (HLG / PQ)** | Encoder supports `HEVCProfileMain10` / `HEVCProfileMain10HDR10` + `COLOR_FormatSurface` + 10-bit EGL config | Automatically offers SDR Rec.709 tone-mapped export |
| **Codecs** | **H.264 (AVC)** default compatibility; **H.265 (HEVC)** high-efficiency 4K; **AV1** where hardware encoder exists (API 29+/33+ newer SoCs) | H.264 Universal Fallback |
| **Audio** | Hardware/Platform **AAC-LC** (`128..320 kbps`, `48kHz` Stereo) or lossless **WAV/FLAC** audio-only export | Standard `192 kbps` AAC-LC |

---

## 2. Zero-Copy Hardware Export Render Loop

```mermaid
flowchart LR
    ExportClock["Deterministic Frame Step\nptsUs = frameIndex * (1e6 / exportFps)"] --> Render["Render DAG\n(:engine:render Shared EGLContext)"]
    Render -->|eglPresentationTimeANDROID + swapBuffers| EncSurface["MediaCodec Video Encoder\n(createInputSurface)"]
    ExportClock --> AudioMix["Offline Float32 Audio Render\n(:engine:audio)"]
    AudioMix --> AudioEnc["MediaCodec AAC Encoder"]
    EncSurface --> Muxer["MediaMuxer / LGPL MP4 Muxer"]
    AudioEnc --> Muxer
    Muxer --> MediaStore["Publish to Movies/MOTIONIX via MediaStore"]
```

### Reliability & Background Execution Guards
1. **Foreground Service (`DATA_SYNC` / `MEDIA_PROCESSING`) + WorkManager:** Exports run inside an Android Foreground Service displaying persistent progress (`%`, ETA, current frame, Cancel action) so OS battery optimizations do not kill long 4K renders when the screen turns off.
2. **Pre-Flight Disk Space Check:** Estimates output size (`(videoBitrate + audioBitrate) * durationSec / 8 * 1.25 safety margin`) and verifies `StatFs` available bytes before starting.
3. **Thermal & Partial Recovery Safety:** Writes to an atomic temp file in app storage and publishes cleanly via `MediaStore.Video.Media` (`IS_PENDING = 1 -> 0`) only after final `muxer.stop()` succeeds, ensuring zero corrupted partial MP4s in the user's Gallery on cancellation.
4. **Extra Export Formats:** Video (`MP4`, `MOV`), Animated `GIF` (palette-quantized), Image Sequence / Still Frame (`PNG`/`JPEG`), and Audio-Only (`AAC`/`WAV`).
