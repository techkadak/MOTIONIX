<div align="center">

# MOTIONIX

### A Free, All-in-One Professional Video Editing, Motion Graphics, VFX, Animation, AI Video Creation and Cinematic Editing Studio for Android

[![License: Apache 2.0](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](LICENSE)
[![Platform: Android](https://img.shields.io/badge/Platform-Android_API_26%2B-3DDC84.svg?logo=android&logoColor=white)](docs/setup-and-build-guide.md)
[![Language: Kotlin](https://img.shields.io/badge/Language-Kotlin_%2B_C%2B%2B20-7F52FF.svg?logo=kotlin&logoColor=white)](architecture/system-architecture.md)
[![UI: Jetpack Compose](https://img.shields.io/badge/UI-Jetpack_Compose-4285F4.svg?logo=jetpackcompose&logoColor=white)](ui-ux/README.md)
[![Graphics: OpenGL ES & Vulkan](https://img.shields.io/badge/Graphics-GLES_3.0%2B_%2F_Vulkan-AC162C.svg)](rendering-engine/opengl-vulkan-pipeline.md)
[![Phase: Specification](https://img.shields.io/badge/Phase-0_Architecture_%26_Specs-orange.svg)](ROADMAP.md)
[![Repo Validation](https://github.com/techkadak/MOTIONIX/actions/workflows/repo-validation.yml/badge.svg)](https://github.com/techkadak/MOTIONIX/actions/workflows/repo-validation.yml)

[Documentation Hub](docs/README.md) • [System Architecture](architecture/system-architecture.md) • [Feature Specs](features/README.md) • [Development Roadmap](ROADMAP.md) • [Contributing](CONTRIBUTING.md)

</div>

---

## Project Introduction

**MOTIONIX** is a free, open-source, **offline-first professional post-production studio for Android** engineered to bring desktop-class multitrack nonlinear video editing, keyframe animation, GPU-accelerated VFX, broadcast color grading, multitrack audio DSP, non-destructive photo editing, and on-device AI intelligence into a unified, responsive mobile application.

Unlike watermarked mobile editors or cloud-locked subscriptions, MOTIONIX executes **100% of core video, audio, shader, and downloaded AI workflows directly on the user's device**, prioritizing creator privacy, hardware zero-copy performance, and reproducible visual parity between live studio preview and final 4K hardware export.

> **Current Repository Phase:** MOTIONIX is in **Phase 0 (Complete Architecture, Governance & Engineering Specification)** preparing for Android codebase implementation upon importing the Master Build Specification. See [`ROADMAP.md`](ROADMAP.md) for phased execution milestones.

---

## Vision & Objectives

1. **Zero Compromises, Zero Watermarks, Free & Open Source:** Deliver full professional creative capabilities under the permissive [Apache License 2.0](LICENSE) with transparent licensing across codecs and assets ([`docs/licensing-and-compliance.md`](docs/licensing-and-compliance.md)).
2. **Desktop Precision, Mobile Ergonomics:** Combine a 60fps virtualized Compose Canvas timeline, magnetic snapping, custom Cubic Bezier curves, and tactile gesture controls tailored for touchscreens and tablets.
3. **Zero-Copy Hardware Performance:** Keep decoded frames inside GPU memory (`MediaCodec` → `SurfaceTexture` OES / `AHardwareBuffer` → OpenGL ES 3.0+ / Vulkan FBO DAG → `MediaCodec InputSurface`) to edit complex multi-layer timelines smoothly and export up to **4K 60fps** where hardware permits.
4. **Offline-First & Privacy-Respecting:** Never gate editing behind internet connectivity or forced logins. Scoped Storage compliance, local project persistence, zero hidden telemetry, and optional Guest-friendly Firebase authentication.

---

## Table of Contents

- [Complete Feature Overview](#complete-feature-overview)
  - [Core Video Editing & Multitrack Timeline](#core-video-editing--multitrack-timeline)
  - [Keyframe Animation & Motion Graphics](#keyframe-animation--motion-graphics)
  - [VFX Effects, Cinematic Filters & Transitions](#vfx-effects-cinematic-filters--transitions)
  - [Color Grading, LUTs & Live GPU Scopes](#color-grading-luts--live-gpu-scopes)
  - [Audio Editing & DSP Studio](#audio-editing--dsp-studio)
  - [Text Animation, Masking & Chroma Key](#text-animation-masking--chroma-key)
  - [AI Studio, Captions, Background Removal, Speed Ramping & Optical Flow](#ai-studio-captions-background-removal-speed-ramping--optical-flow)
  - [Templates, Presets & Integrated Photo Editor](#templates-presets--integrated-photo-editor)
  - [Professional Export & Hardware 4K Support](#professional-export--hardware-4k-support)
  - [Offline Editing, Firebase Auth, Project Management, Themes & Security](#offline-editing-firebase-auth-project-management-themes--security)
- [Technical Architecture](#technical-architecture)
- [Development Roadmap](#development-roadmap)
- [Installation & Build Instructions](#installation--build-instructions)
- [Repository Structure](#repository-structure)
- [License & Community](#license--community)

---

## Complete Feature Overview

Every major capability in MOTIONIX is documented with a dedicated 10-point engineering specification inside [`features/`](features/README.md).

### Core Video Editing & Multitrack Timeline
- **Video Editing Capabilities ([F-01](features/01-video-editing-core.md)):** Non-destructive head/tail trim, split-at-playhead, standard & Ripple Delete, Slip & Slide edits, freeform/aspect crop (`16:9`, `9:16`, `1:1`, `4:5`, `21:9`), canvas Fit/Fill/Blurred Backdrop, 2D spatial transform (drag/pinch/rotate with safe-zone snap guides), background short-GOP **Reverse** proxy support, **Freeze Frame** extraction, duplicate, replace-preserving-attributes, and detach audio.
- **Professional Multitrack Timeline ([F-02](features/02-multitrack-timeline.md)):** Microsecond-accurate (`Long`) nonlinear timeline supporting `V1` magnetic primary track, unlimited `V2..Vn` video/PiP overlays, `T1..Tn` text/motion graphic tracks, `ADJ` adjustment layers, and `A1..An` audio tracks. Features track Mute/Solo/Hide/Lock, pinch-to-zoom (`10 px/s` to `1200 px/s` single-frame grid), magnetic edge/marker/beat snapping, asynchronous video filmstrips, and zoomable audio waveform mipmaps.

### Keyframe Animation & Motion Graphics
- **Keyframe Animation ([F-03](features/03-keyframe-animation.md)):** Animate Position, Scale, Rotation, Anchor, Opacity, Color Adjustments, Effect Uniforms, Mask Vertices, and Audio Gain/Pan. Includes `Linear`, `Hold`, `Ease In/Out`, `Spring`, and an interactive **Cubic Bezier Curve Graph Editor**, plus velocity-preserving curve splitting across cuts.
- **Motion Graphics ([F-04](features/04-motion-graphics.md)):** Resolution-independent SDF vector shapes (rectangles, circles, stars, arrows, callouts), **Lottie JSON** and **SVG** overlays synchronized strictly to timeline progress, editable animated Lower Thirds, deterministic procedural particle emitters (snow, embers, bokeh, confetti), and nested **Compound Clips**.

### VFX Effects, Cinematic Filters & Transitions
- **VFX Effects ([F-05](features/05-vfx-effects.md)):** Reorderable GPU effect stack supporting Dual-Kawase & Gaussian Blur, Motion/Zoom Blur, Bloom/Glow, Halation, Light Leaks, Chromatic Aberration, Distortion/Shockwave, Glitch/RGB Split, VHS/CRT Retro, Camera Shake, and Frame Echo — applicable per clip or across global **Adjustment Layers**.
- **Cinematic Filters ([F-06](features/06-cinematic-filters.md)):** Curated analog film stocks, Noir/Bleach Bypass, Teal & Orange, and Vintage looks paired with procedural 35mm film grain, optical vignette, `0–100%` intensity blending, Apply-to-All, and press-and-hold Before/After compare.
- **Transitions ([F-07](features/07-transitions.md)):** Dual-input GLSL A/B transitions (Cross Dissolve, Dip to Black/White, Whip Pan, Zoom Blur, Spin Swirl, Directional Wipes, Glitch Cut, Light Leak Burn, 3D Page Flip/Cube) with pre-warmed dual decoding and paired equal-power audio crossfades.

### Color Grading, LUTs & Live GPU Scopes
- **Color Grading ([F-08](features/08-color-grading.md)):** Deterministic `RGBA16F` (with `RGBA8` fallback) GPU grading pipeline featuring Exposure (`EV`), White Balance (Temp/Tint), Contrast/Highlights/Shadows/Whites/Blacks, **3-Way Lift/Gamma/Gain Color Wheels**, **Master & RGB Spline Curves**, **8-Band Selective HSL**, and real-time GPU **Luma Waveform**, **RGB Parade**, **Vectorscope (skin-tone I-line)**, and **Histogram**.
- **LUT Support ([F-09](features/09-lut-support.md)):** Import custom Adobe `.cube` 1D & 3D LUTs (`17³` through `65³`) alongside bundled starter LUTs; supports separate Technical Input conversion and Creative Look slots rendered via hardware `GL_TEXTURE_3D` trilinear/tetrahedral sampling with adjustable intensity.

### Audio Editing & DSP Studio
- **Audio Editing ([F-10](features/10-audio-editing.md)):** Native C++20 **Google Oboe** (`48kHz` float32 PCM) multitrack mixer with per-clip gain keyframes, fade handles, stereo pan, **5-Band Parametric EQ**, **Dynamics Compressor + Brickwall Limiter**, offline **Voice Isolation / Noise Reduction**, **Sidechain Auto-Ducking** (Voiceover ducking Music), automatic **Beat Detection** markers, **WSOLA** pitch-preserved time stretching, and sync-locked **Voiceover Recording**.

### Text Animation, Masking & Chroma Key
- **Text Animation ([F-11](features/11-text-animation.md)):** Rich typography with gradient fills, multi-layer shadows, outlines, outer glow, background pills, curved/path text, custom `.ttf`/`.otf` font import, full multi-script Unicode (including Devanagari/Hindi & RTL) safety, and staggered per-character/per-word/per-line kinetic **In/Out/Loop** animators.
- **Masking & Chroma Key ([F-12](features/12-masking-and-chroma-key.md)):** Keyframable geometric SDF masks (Linear, Mirror, Radial, Rectangle, Star, Heart) and custom **Bezier Pen Masking** with feathering, expansion, inversion, and Effect-Only isolation; **YCbCr Chroma Key** with magnifier-loupe eyedropper and luminance-preserving **Spill Suppression** + **Luma Key**.

### AI Studio, Captions, Background Removal, Speed Ramping & Optical Flow
- **AI Studio ([F-13](features/13-ai-studio.md)):** Modular offline-first ML hub powered by LiteRT (TFLite GPU/NNAPI), MediaPipe, and quantized native runtimes — featuring **Smart Cut / Silence Remover**, **Scene Cut Detection**, **Smart Auto-Reframe** (`16:9` → `9:16`/`1:1` subject tracking keyframes), **AI Video Enhance/Denoise**, plus an explicit privacy-gated **Generative Storyboard / AI Video Creation** workflow adapter.
- **AI Captions ([F-14](features/14-ai-captions.md)):** 100% offline speech-to-text transcription (quantized Whisper + VAD) producing word-level synchronized animated captions, searchable batch text editing, viral highlight styles, and `.srt`/`.vtt`/`.ass` import/export.
- **Background Removal ([F-15](features/15-background-removal.md)):** Green-screen-free portrait/subject segmentation with TFLite GPU delegate, guided edge refinement, temporal EMA anti-flicker smoothing, and seamless text-behind-subject layering.
- **Speed Ramping ([F-16](features/16-speed-ramping.md)):** Constant (`0.1x–16x`) and variable Bezier speed curves backed by monotonic numerical integral time-remapping (zero backward frame jumps), dynamic timeline resizing, and WSOLA audio pitch preservation.
- **Optical Flow ([F-17](features/17-optical-flow.md)):** Bidirectional motion-vector frame interpolation (Vulkan/GLES compute hybrid with scene-cut guard and automatic Frame Blending fallback) turning standard `24/30fps` footage into fluid slow motion.

### Templates, Presets & Integrated Photo Editor
- **Templates & Presets ([F-18](features/18-templates-and-presets.md)):** Slot-based `.mnx-template` editing with proportional `[0..1]` keyframe adaptation, replaceable media slots, and saveable custom Color, Text, and VFX stack presets.
- **Photo Editor ([F-19](features/19-photo-editor.md)):** Non-destructive companion still-image & YouTube/Reels thumbnail studio sharing MOTIONIX's GPU color grading, `.cube` LUTs, AI background removal, SDF shapes, typography, collage frames, and transparent `PNG` / `JPEG` / `WebP` export.

### Professional Export & Hardware 4K Support
- **Professional Export ([F-20](features/20-professional-export-4k.md)):** Live `MediaCodecList` hardware probing supporting **480p to 4K UHD (`3840x2160`) up to 60fps** and **10-bit HDR (HEVC Main10)** *where device hardware permits*, alongside **H.264 (AVC)**, **H.265 (HEVC)**, **AV1**, custom bitrate controls, Animated GIF, Audio-Only (`AAC`/`WAV`), and Still Frame export. Executes deterministically via zero-copy `EGLSurface → MediaCodec InputSurface` inside a reliable Android Foreground Service with pre-flight storage & thermal safety checks.

### Offline Editing, Firebase Auth, Project Management, Themes & Security
- **Offline Editing ([F-21](features/21-offline-editing.md)):** Zero internet dependency across all core timeline, VFX, color, audio, photo, and export workflows; SHA-256 verified downloadable offline AI packs.
- **Firebase Authentication ([F-22](features/22-firebase-authentication.md)):** Strictly optional Google Sign-In (Credential Manager) & Email/Password via `:core:auth` for profile/preset sync — Guest Mode provides full editing parity with zero login walls, and FOSS builds compile cleanly without `google-services.json`.
- **Project Management ([F-23](features/23-project-management.md)):** Project Dashboard, atomic crash-recovery autosave journal (`autosave.json` + Room WAL), version snapshots, 100+ step command-coalesced Undo/Redo, missing-media relinking, portable `.mnx` project backups, and safe cache storage analyzer.
- **Themes & Customization ([F-24](features/24-themes-and-customization.md)):** Studio Neutral Dark (color-grading accurate), True AMOLED Black, High-Contrast Studio Light, Material You Dynamic Color (with color-neutral preview surround isolation), resizable workspace splitter, track density, and left-handed mode.
- **Privacy & Security ([F-25](features/25-privacy-and-security.md)):** Strict Android Scoped Storage (`PhotoPicker` / SAF), zero hidden telemetry/ads, Zip-Slip & `.cube`/`.srt` parser hardening, native memory overflow guards, and zero committed secrets ([`SECURITY.md`](SECURITY.md)).

---

## Technical Architecture

MOTIONIX is architected using **Multi-Module Clean Architecture**, **MVVM + Unidirectional Data Flow (UDF)** in **Kotlin & Jetpack Compose**, **Dagger Hilt**, **Room + DataStore**, and isolated real-time native media/GPU pipelines.

```mermaid
flowchart TB
    UI["Presentation (:app, :feature:*, :core:ui)\nJetpack Compose + Custom Canvas Timeline"] -->|Typed Commands| TL["Domain & Timeline (:engine:timeline)\nPure Kotlin Immutable Snapshot + Undo/Redo"]
    TL -->|Room WAL + Autosave| DB[":core:database & :core:datastore\nRoom SQLite + Preferences DataStore"]
    UI -->|Optional Auth| AUTH[":core:auth\nFirebase Auth / Offline Guest Stub"]
    TL -->|RenderFramePlan @ PTS| RENDER[":engine:render + :engine:effects + :engine:animation\nShared EGLContext, OpenGL ES 3.0+ / Vulkan, GLSL, LUTs"]
    TL -->|AudioMixPlan @ PTS| AUDIO[":engine:audio\nC++20 Google Oboe, Float32 DSP, WSOLA, EQ, Ducking"]
    MEDIA[":engine:media\nMedia3, Hardware MediaCodec Pool, Proxy, LGPL Demux"] -->|OES Texture| RENDER
    MEDIA -->|Decoded PCM| AUDIO
    AI[":engine:ai\nLiteRT GPU/NNAPI, MediaPipe, Whisper ASR, Optical Flow"] -->|Masks, Flow, Captions| TL
    RENDER -->|Display SurfaceView| UI
    EXPORT[":engine:export\nHardware Prober + Zero-Copy MediaCodec Surface + Foreground Service"] -->|Drives Export Loop| RENDER
    EXPORT -->|Offline Mix| AUDIO
```

### Key Architectural Highlights
- **Module Communication:** `:feature:*` layers emit immutable `EditorCommand` intents to `:engine:timeline`, observing `StateFlow<TimelineSnapshot>`. Real-time render & audio threads read lock-free atomic evaluation plans without blocking Compose UI.
- **Media3, MediaCodec & FFmpeg Boundary:** Hardware decoding/encoding runs through Android `Media3` & `MediaCodec`; any fallback container/exotic format bridge stays isolated behind an LGPL-2.1 boundary so MOTIONIX's Apache-2.0 license remains 100% clean ([`video-engine/media3-mediacodec-ffmpeg.md`](video-engine/media3-mediacodec-ffmpeg.md)).
- **Detailed Architecture Docs:**
  - [`architecture/system-architecture.md`](architecture/system-architecture.md) — Complete Gradle module map & cross-module contracts
  - [`architecture/data-persistence.md`](architecture/data-persistence.md) — Room ERD, DataStore, autosave & `.mnx` archive schema
  - [`architecture/dependency-injection-and-threading.md`](architecture/dependency-injection-and-threading.md) — Hilt scopes & A/V clock synchronization

---

## Development Roadmap

MOTIONIX follows an 8-phase engineering execution roadmap defined completely in [**`ROADMAP.md`**](ROADMAP.md):

| Phase | Milestone | Priority | Status |
| --- | --- | --- | --- |
| **Phase 0** | Repository Governance, Architecture & 25 Complete Feature Specs | P0 | **Done** |
| **Phase 1** | Android Gradle Bootstrap, Compose Shell, Room/DataStore & Project Management | P0 | **Next** (Awaiting Master Spec ZIP) |
| **Phase 2** | Media3/MediaCodec Pool, Proxy Engine & 60fps Multitrack Timeline | P0 | Planned |
| **Phase 3** | OpenGL ES/Vulkan Render DAG, VFX Suite, Cinematic Filters, Transitions & Masks | P0 | Planned |
| **Phase 4** | Keyframe Bezier Engine, SDF Motion Graphics, Lottie & Kinetic Typography | P1 | Planned |
| **Phase 5** | Color Grading Wheels/Curves/Scopes, `.cube` 3D LUTs & Oboe Audio DSP | P1 | Planned |
| **Phase 6** | AI Studio, Offline Whisper Captions, Background Matting & Optical Flow | P1 | Planned |
| **Phase 7** | Integrated Photo Editor, Templates/Presets & 4K Hardware Export Engine | P0 | Planned |
| **Phase 8** | Optional Firebase Auth, Full Themes, Macrobenchmarks & v1.0.0 Release | P1 | Planned |

---

## Installation & Build Instructions

> **Phase 0 Notice:** Android Gradle source files are intentionally deferred until the Master Build Specification ZIP is imported in Phase 1. Currently, this repository hosts complete architecture, specifications, CI validation, and project governance.

### 1. Clone & Validate Repository Today
```bash
git clone https://github.com/techkadak/MOTIONIX.git
cd MOTIONIX
```
Every push and pull request runs automated checks in [`.github/workflows/repo-validation.yml`](.github/workflows/repo-validation.yml) verifying directory structure, 10-section feature spec integrity, relative Markdown links, YAML syntax, and zero committed secrets.

### 2. Target Toolchain for Android Implementation (Phase 1+)
- **JDK:** Java 17 / 21 LTS
- **Android SDK:** `compileSdk 35`, `targetSdk 35`, `minSdk 26`
- **Android NDK / CMake:** NDK r26d/r27 + CMake 3.22.1+ (`arm64-v8a`, `armeabi-v7a`)
- **Optional Firebase:** Place local `app/google-services.json` (gitignored) for Firebase builds, or compile FOSS/Offline variants cleanly with zero Firebase credentials. See [`docs/setup-and-build-guide.md`](docs/setup-and-build-guide.md).

---

## Repository Structure

```text
MOTIONIX/
├── README.md                       # Complete product & engineering overview
├── LICENSE                         # Apache License 2.0
├── CONTRIBUTING.md                 # Contribution workflow, commits & coding standards
├── CODE_OF_CONDUCT.md              # Contributor Covenant v2.1
├── CHANGELOG.md                    # Keep a Changelog history
├── ROADMAP.md                      # Phase 0–8 execution plan & acceptance criteria
├── SECURITY.md                     # Vulnerability disclosure, privacy & secrets policy
├── .gitignore                      # Android, Gradle, NDK, Firebase & secrets exclusions
├── .github/
│   ├── PULL_REQUEST_TEMPLATE.md    # Architecture, testing & secrets PR checklist
│   ├── ISSUE_TEMPLATE/             # Bug report, feature request & docs templates
│   └── workflows/                  # Automated CI validation workflow
├── docs/                           # Documentation hub, licensing matrix, build guide, glossary
├── architecture/                   # System architecture, Room/DataStore persistence, Hilt/threads
├── features/                       # 25 detailed 10-section feature specifications
├── ui-ux/                          # Design tokens, studio themes, screen flows & wireframes
├── video-engine/                   # Microsecond timeline model & Media3/MediaCodec/FFmpeg spec
├── rendering-engine/               # OpenGL ES 3.0+ & Vulkan FBO rendering pipeline
├── motion-graphics/                # Keyframe math, SDF vectors, Lottie & particle engine
├── effects-library/                # GLSL VFX & filter catalog + adjustment layer spec
├── transitions/                    # Dual-input transition shaders & paired audio crossfades
├── color-grading/                  # Grading pipeline order, .cube 3D LUTs & GPU scopes
├── audio-engine/                   # Google Oboe float32 bus, EQ, compressor, WSOLA, ducking
├── ai-studio/                      # LiteRT/MediaPipe/Whisper offline pipelines & model packs
├── firebase/                       # Optional Firebase Auth, Guest parity & security rules
├── export-engine/                  # Hardware probing, zero-copy 4K Surface encode & Foreground Service
├── testing/                        # Test pyramid, SSIM golden-frames & SoC compatibility matrix
├── assets/                         # Asset provenance, license & size budget guidelines
└── screenshots/                    # UI screenshot guidelines & planned showcase registry
```

---

## License & Community

- **License:** Distributed under the [**Apache License, Version 2.0**](LICENSE). See [**Licensing & Codec Compliance**](docs/licensing-and-compliance.md) for our Apache-2.0 rationale and third-party FFmpeg/Media3/AI model compliance boundaries.
- **Security:** Please report vulnerabilities responsibly via GitHub Private Security Advisories as detailed in [**`SECURITY.md`**](SECURITY.md).
- **Contributing:** We welcome architecture reviews, shader specs, bug reports, and upcoming implementation PRs! Read [**`CONTRIBUTING.md`**](CONTRIBUTING.md) before getting started.
