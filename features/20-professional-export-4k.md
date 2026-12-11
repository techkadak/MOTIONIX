# Feature Specification: Professional Export Engine & 4K Support

## 1. Feature Name
Professional Export Engine & Hardware-Accelerated 4K Support

## 2. Purpose
Deliver fast, visually faithful, crash-free video, audio, and image exports — supporting up to `4K 60fps` and 10-bit HDR where device hardware permits — reliably in the background with clear hardware capability diagnostics.

## 3. Complete Functionality
- **Resolution & Framerate Matrix:** `480p`, `720p`, `1080p (Full HD)`, `1440p (2K)`, and `2160p (4K UHD)` at `24`, `25`, `30`, `50`, or `60 fps` (dynamically unlocked/badged via live `MediaCodecList` device probing).
- **Codec & Bitrate Control:**
  - *H.264 (AVC):* Maximum universal sharing compatibility.
  - *H.265 (HEVC):* High-efficiency 4K & optional 10-bit HDR (where device supports `HEVCProfileMain10`).
  - *AV1:* Enabled automatically on modern devices exposing hardware AV1 encoding.
  - *Bitrate Modes:* Preset tiers (`Low`, `Recommended`, `High`, `Master`) + Custom Mbps slider (`2..120 Mbps`) and `VBR`/`CBR` support where encoder exposes it.
- **Additional Export Formats:** MP4/MOV video, Animated GIF (adaptive palette), Audio-Only (`AAC` / `WAV`), and Still Frame (`PNG` / `JPEG`).
- **Reliable Background Export:** Runs inside an Android Foreground Service with persistent notification (`Progress %`, `Elapsed / ETA`, `Cancel`) and `WorkManager` recovery guards.
- **Pre-Flight Safety Checks:** Checks available storage space (`StatFs`), battery/thermal warning advisory for long 4K jobs, and validates output via `MediaStore` atomic `IS_PENDING` publish.

## 4. User Interaction
- Tap `Export` in Studio Top Bar -> configure Resolution, FPS, Codec, and Quality slider -> inspect live **Estimated File Size** and hardware support badge -> tap `Export Video`.
- Monitor render progress with optional preview thumbnail updates -> share directly to Gallery, YouTube, Reels, or copy file on completion.

## 5. UI Requirements
- Clean Export Sheet clearly marking hardware-unsupported options (e.g., tooltip `"Your device GPU/encoder supports up to 4K 30fps"` instead of silently failing mid-export!).
- Clear disk-space check card (`Estimated: 420 MB | Available: 14.2 GB`).

## 6. Technical Implementation
- Driven by `:engine:export` ([`export-engine/export-pipeline-and-4k.md`](../export-engine/export-pipeline-and-4k.md)):
  - Probing inspects `MediaCodecInfo.VideoCapabilities` on hardware encoders (`!isSoftwareOnly`).
  - Shared `EGLContext` renders deterministic frame timestamps (`ptsUs = frameIdx * frameDurationUs`) into `MediaCodec.createInputSurface()` via `EGLExt.eglPresentationTimeANDROID()` for zero-copy hardware encoding.
  - Audio mixes offline on the exact float32 C++ DSP graph -> `MediaCodec` AAC encoder -> interleaved into `MediaMuxer`.

## 7. Dependencies
- `:engine:export`
- `:engine:render`, `:engine:media`, `:engine:audio`, `:engine:timeline`
- `:feature:export`
- Android `WorkManager` & Foreground Service APIs

## 8. Performance Considerations
- Zero-copy `Surface` encoding runs significantly faster than CPU frame-readback pipelines and avoids Java heap exhaustion during 4K renders.
- Monitors `PowerManager.ThermalStatus` during sustained 4K exports, gracefully throttling frame submission pacing slightly if thermal status hits `CRITICAL` instead of crashing.

## 9. Testing Requirements
- **Unit Tests:** Bitrate/file-size estimator math, `MediaCodecList` capability filter logic, `StatFs` insufficient-storage guard.
- **Instrumented Tests:** Export `1080p30` and (on supported test devices) `4K30/60` multi-track test projects in background with screen off; verify output MP4 plays cleanly and duration/FPS/audio match specification.

## 10. Completion Criteria
- [ ] Zero corrupted Gallery files if user cancels or device runs low on storage mid-export.
- [ ] Exported output matches live studio preview color, keyframes, masks, and audio mix cleanly.
- [ ] Device capability probing prevents unsupported codec/resolution crashes across diverse Android SoCs.
