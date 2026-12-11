# Licensing & Third-Party Codec Compliance

## 1. Primary License Choice: Apache License 2.0

**MOTIONIX** is licensed under the [**Apache License, Version 2.0**](../LICENSE).

### Why Apache License 2.0 Over Alternatives?

| Criterion | Apache License 2.0 (Chosen) | MIT License | GNU GPL v3.0 |
| --- | --- | --- | --- |
| **Explicit Patent Grant** | Yes (Section 3 protects users & contributors from patent retaliation) | No explicit patent grant | Yes |
| **Android & Jetpack Ecosystem Alignment** | Native fit (AOSP, Kotlin, Jetpack Compose, Media3, TensorFlow Lite, Material Components) | Compatible | Copyleft conflict with proprietary/OEM SDKs & Play Store requirements |
| **Trademark Protection** | Explicitly reserves project trademarks ("MOTIONIX") while permitting code reuse | Silent on trademarks | Grants code rights only |
| **Enterprise & Community Adoption** | Encourages broad mobile OEM, creator, and contributor participation without legal ambiguity | Broad, but lacks patent shield | Strong copyleft restricts closed plugins or optional store distribution |
| **Firebase / Google Play Services Compatibility** | Fully compatible with Apache-2.0 Firebase Android SDKs | Compatible | Potential GPL license incompatibility with non-GPL proprietary Play Services dependencies |

**Summary Decision:** Apache-2.0 provides maximum developer freedom, explicit patent protection critical in video/codec engineering, clean trademark protection for the MOTIONIX brand, and frictionless compatibility with the Android Jetpack, Media3, LiteRT, and Firebase ecosystems.

---

## 2. Video/Audio Codec & FFmpeg Licensing Isolation Policy

Video editing apps often face critical legal pitfalls around **FFmpeg** (`LGPL-2.1` vs `GPL-2.0/3.0`) and patented codec implementations (`libx264`, `libx265`). MOTIONIX enforces a strict architectural boundary:

1. **Primary Decoding & Encoding Uses Android Platform Hardware (`Media3` + `MediaCodec`):**
   - `androidx.media3` is Apache-2.0 licensed.
   - Hardware video decoding/encoding (`H.264/AVC`, `H.265/HEVC`, `VP9`, `AV1`) delegates to device vendor `MediaCodec` HALs provided by Android OS, avoiding bundled GPL software encoder binaries and maximizing battery/4K performance.
2. **Container & Edge-Format Handling (FFmpeg / Alternatives):**
   - Wherever fallback demuxing, muxing, waveform extraction, or non-MediaCodec formats (e.g., ProRes decode, GIF palette generation, complex audio stream mapping) are required:
     - **Option A (Preferred):** Use **LGPL-2.1-configured FFmpeg** built *without* `--enable-gpl` and *without* `--enable-nonfree` (excluding `libx264`/`libx265`), packaged as dynamically linked shared libraries (`.so`) behind a clean C ABI wrapper so end users/contributors retain LGPL relinking rights and full source build scripts are published.
     - **Option B (Pure Permissive Fallback):** Use Apache/BSD/MIT native libraries (e.g., Media3 Transformer/Muxer, `libwebm`, `oboe`, `dr_wav`/`miniaudio`, `libyuv` BSD-3-Clause) wherever FFmpeg is unnecessary.
3. **Strict Prohibition on GPL Encoders in Official Core Builds:**
   - Official MOTIONIX distributions **must never** link GPL-only FFmpeg builds into the Apache-2.0 core APK.

---

## 3. Third-Party Dependency License Matrix

| Component / Library | Expected License | Usage in MOTIONIX | Compliance Obligation |
| --- | --- | --- | --- |
| Kotlin, Coroutines, Flow | Apache-2.0 | Application & domain logic | Retain notices |
| Jetpack Compose, Room, Hilt, DataStore | Apache-2.0 | UI, DI, persistence | Retain notices |
| AndroidX Media3 (`exoplayer`, `transformer`, `muxer`) | Apache-2.0 | Timeline playback & muxing support | Retain notices |
| Google Oboe | Apache-2.0 | Low-latency native audio I/O | Retain notices |
| Lottie Android | Apache-2.0 | Motion graphics vector overlays | Retain notices |
| LiteRT / TensorFlow Lite & MediaPipe | Apache-2.0 | On-device segmentation, AI inference | Retain notices + model attribution |
| Firebase Android SDKs | Apache-2.0 | Optional Auth & remote config/sync | Retain notices; exclude proprietary Play Services |
| Whisper.cpp / GGML (if used for offline ASR) | MIT | On-device AI speech-to-text captions | Retain MIT copyright notice |
| `libyuv` | BSD-3-Clause | Fast NEON YUV/RGB conversions | Retain BSD notice |
| Bundled Fonts (e.g., Inter, Roboto, Montserrat, Bebas) | SIL OFL 1.1 / Apache-2.0 | Typography & text animation presets | Include OFL font license files in `NOTICE` & UI credits |
| Bundled LUTs / SFX / Motion Templates | CC0 / MIT / Original MOTIONIX | Built-in creative assets | Verify provenance before committing to `assets/` |

---

## 4. In-App Attribution Requirement

When MOTIONIX compiles into an APK/AAB, an **Open Source Licenses & Attributions** screen inside Settings (`About → Open Source Licenses`) must surface:
- Full Apache-2.0 license text for MOTIONIX.
- Generated third-party library attribution notices (e.g., via Gradle AboutLibraries or license plugin).
- Model card & font attribution credits for bundled offline AI weights and typography.
