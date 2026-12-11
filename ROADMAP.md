# MOTIONIX Development Roadmap

This roadmap defines the complete, phase-by-phase engineering plan to take **MOTIONIX** from architectural specification to a production-grade, 4K-capable, offline-first Android video editing, VFX, motion graphics, and AI creative studio.

---

## Priority & Status Legend

| Tag | Meaning |
| --- | --- |
| **P0 — Critical** | Foundational capability required before downstream phases or release |
| **P1 — High** | Core professional editing or creative differentiation feature |
| **P2 — Standard** | Value-add creative tooling, cloud optionality, or advanced polish |
| **Done** | Completed and verified in repository |
| **Next** | Awaiting Master Build Specification ZIP import to begin implementation |
| **Planned** | Scheduled in upcoming engineering phases |

---

## Phase Overview

```mermaid
flowchart LR
    P0["Phase 0\nRepo & Specs"] --> P1["Phase 1\nCore & Project Engine"]
    P1 --> P2["Phase 2\nMedia3 & Multitrack Timeline"]
    P2 --> P3["Phase 3\nOpenGL/Vulkan Render & VFX"]
    P3 --> P4["Phase 4\nKeyframes, Motion & Text"]
    P3 --> P5["Phase 5\nColor Grading, LUTs & Audio DSP"]
    P4 --> P6["Phase 6\nAI Studio, Optical Flow & Matting"]
    P5 --> P6
    P5 --> P7["Phase 7\nPhoto Editor, Templates & 4K Export"]
    P6 --> P7
    P7 --> P8["Phase 8\nFirebase Auth, Themes & Production Hardening"]
```

---

## Phase 0: Repository Foundation & Engineering Specifications
- **Status:** Done
- **Priority:** P0 — Critical
- **Dependencies:** None

### Milestones & Deliverables
- Public GitHub repository setup (`techkadak/MOTIONIX`), Apache-2.0 licensing, security policy, and contributor governance.
- Complete multi-module Clean Architecture, Room/DataStore schema, Hilt/Threading contracts.
- 25 detailed feature specifications covering all editing, VFX, audio, AI, photo, export, offline, auth, and security capabilities.
- Subsystem deep-dives for timeline, rendering, audio DSP, AI pipelines, export, and QA test strategy.
- Automated repository & link/secret validation CI workflow.

### Acceptance Criteria
- [x] Every root governance file, domain folder, and 25 feature specs exist and contain zero generic placeholders.
- [x] GitHub topics, issue templates, PR template, and CI validation pass cleanly on `main`.
- [x] Zero Android source files committed prematurely; ready for Master Build Specification ZIP.

---

## Phase 1: Android Project Bootstrap, Core Architecture & Project Management
- **Status:** Implemented (Debug APK + Core Unit Tests verified; ongoing UI/device hardening)
- **Priority:** P0 — Critical
- **Dependencies:** Phase 0

### Scope & Modules
- Multi-module Gradle setup (`:app`, `:core:common`, `:core:model`, `:core:database`, `:core:datastore`, `:core:ui`).
- Jetpack Compose Material 3 shell, navigation graph, Material You + Studio Dark/AMOLED themes.
- Room database, DataStore preferences, Scoped Storage media access (`MediaStore` / `PhotoPicker`), Project Dashboard, Autosave transaction log, Undo/Redo command stack.

### Milestones & Acceptance Criteria
- [ ] Cold start to Project Dashboard under 1.2s on mid-range Snapdragon/Dimensity devices.
- [ ] Create, duplicate, rename, delete, relink, and crash-recover projects deterministically with 100% unit test coverage on Undo/Redo stack.
- [ ] StrictMode clean on main thread (zero disk I/O or database queries on UI thread).

---

## Phase 2: Media Ingestion, Proxy Engine & Multitrack Timeline Core
- **Status:** Planned
- **Priority:** P0 — Critical
- **Dependencies:** Phase 1

### Scope & Modules
- `:engine:timeline` and `:engine:media`.
- Immutable microsecond-accurate timeline graph (`Project -> Track -> Clip`).
- Core editing operations: Trim, Split, Ripple Delete, Insert, Overwrite, Slip/Slide, Crop, Flip/Rotate, Freeze Frame, Reverse, Aspect Ratio presets.
- Multitrack Compose Canvas UI: pinch-to-zoom, playhead scrub, magnetic snapping, video thumbnail strip extraction, audio peak waveform mipmaps, background proxy transcoding (`720p`/`540p`).

### Milestones & Acceptance Criteria
- [ ] 60fps smooth timeline scrolling and zoom with 10+ tracks and 50+ clips on a mid-range device.
- [ ] Frame-accurate seeking (`±1 frame` tolerance) across H.264/HEVC MP4 sources.
- [ ] Automated unit tests verifying zero-gap/zero-overlap invariants on all timeline mutations.

---

## Phase 3: GPU Rendering Pipeline, Transitions, VFX & Cinematic Filters
- **Status:** Planned
- **Priority:** P0 — Critical
- **Dependencies:** Phase 2

### Scope & Modules
- `:engine:render`, `:engine:effects`.
- Shared `EGLContext` + Offscreen FBO ping-pong DAG + `SurfaceTexture` external OES ingestion + adaptive preview downscaler.
- Dual-input Transition Shader engine (`progress 0..1`) + Adjustment Layer compositing.
- Core VFX shader library (Gaussian/Kawase/Motion Blur, Glow/Bloom, Distortion, Glitch/VHS, Chromatic Aberration, Vignette, Film Grain) and Cinematic Filter packs.
- Masking (Linear, Radial, Rectangle, Star, Bezier) + Chroma Key / Luma Key with spill suppression.

### Milestones & Acceptance Criteria
- [ ] Real-time 30/60fps preview with 3 simultaneous video layers + 2 adjustment/VFX passes at `1080p` preview scale.
- [ ] Zero GL resource leaks across 500 consecutive scrub/play/pause/background/foreground cycles.
- [ ] Golden-frame SSIM visual regression tests passing across Adreno and Mali GPUs.

---

## Phase 4: Keyframe Engine, Motion Graphics & Kinetic Typography
- **Status:** Planned
- **Priority:** P1 — High
- **Dependencies:** Phase 3

### Scope & Modules
- `:engine:animation`.
- Property keyframe graph (`Position X/Y`, `Scale X/Y`, `Rotation`, `Anchor`, `Opacity`, `Effect Parameters`, `Mask Paths`, `Audio Volume/Pan`).
- Custom Cubic Bezier curve editor, easing presets, Spring interpolator, Speed Ramping time-remap curve evaluator.
- Vector Shapes, SVG/Lottie GPU rasterization, Lower Thirds, Particle Emitters, Compound Clips.
- Rich Typography engine: custom `.ttf`/`.otf` import, outlines, multi-shadows, gradients, per-character/per-word kinetic text animators.

### Milestones & Acceptance Criteria
- [ ] Deterministic interpolation verified mathematically across Linear, Bezier, Hold, and Time-Remap curves.
- [ ] Smooth 60fps Lottie overlay + kinetic text rendering synchronized to timeline microsecond clock.

---

## Phase 5: Color Grading Suite, LUTs & Multitrack Audio DSP Engine
- **Status:** Planned
- **Priority:** P1 — High
- **Dependencies:** Phase 3

### Scope & Modules
- Color Grading & Scopes: Exposure, Contrast, Highlights/Shadows, Temp/Tint, Lift/Gamma/Gain color wheels, RGB/Luma Bezier curves, HSL selective tuning, GPU Waveform/Vectorscope/RGB Parade/Histogram.
- `.cube` 1D/3D LUT parser (`GL_TEXTURE_3D` trilinear & tetrahedral interpolation) + custom LUT import.
- `:engine:audio`: Low-latency Oboe/AudioTrack output, float32 PCM mixing bus, 5-band Parametric EQ, Compressor/Limiter, Voiceover recording, Beat detection, Auto-Ducking, Pitch-preserved WSOLA time-stretching, Denoiser.

### Milestones & Acceptance Criteria
- [ ] Sample-accurate A/V sync drift `< 15ms` over a 10-minute multitrack timeline.
- [ ] Validated `.cube` LUT parsing against malformed headers, oversized LUTs, and edge-case color clamping.

---

## Phase 6: AI Studio, Optical Flow, Background Removal & Auto-Captions
- **Status:** Planned
- **Priority:** P1 — High
- **Dependencies:** Phase 4, Phase 5

### Scope & Modules
- `:engine:ai` (LiteRT / TFLite GPU & NNAPI delegates, MediaPipe, offline ASR via Whisper.cpp/Vosk, modular downloadable offline model packs).
- AI Auto-Captions (word-level timestamps, SRT/VTT/ASS import-export, viral caption styling).
- AI Background Removal & Matting (real-time preview model + high-precision export pass + temporal edge smoothing).
- Optical Flow motion interpolation (Vulkan/Compute block-matching + ML hybrid with frame-blend fallback for smooth slow-motion).
- AI Studio hub: Smart Cut/Silence Remover, Scene Detection, Auto-Reframe (9:16 / 1:1 / 16:9), AI Enhance/Upscale, optional opt-in Generative Storyboard/API adapter.

### Milestones & Acceptance Criteria
- [ ] Offline speech-to-text captions generated locally without internet once model pack is cached.
- [ ] Background removal sustains `>= 24fps` preview on flagship/upper-mid-tier SoCs and deterministic full-frame matting on export.

---

## Phase 7: Photo Editor, Templates/Presets & 4K Export Engine
- **Status:** Planned
- **Priority:** P0 — Critical
- **Dependencies:** Phase 5, Phase 6

### Scope & Modules
- Integrated Non-Destructive Photo & Thumbnail Editor (shared GLSL color/LUT/filter/text/mask pipeline, RAW/JPEG/PNG/WEBP, collage/aspect canvases, frame capture from timeline).
- Templates & Reusable Presets Engine (`.mnx-template` schema, replaceable media slots, effect/text/color preset browser, offline pack distribution).
- `:engine:export`: Hardware `MediaCodecList` capability probing, zero-copy `EGLSurface -> MediaCodec InputSurface` encoding, H.264/HEVC/AV1 up to `4K 60fps` (hardware-permitting), 10-bit HDR passthrough/tone-mapping where supported, Foreground Service + WorkManager reliable background export, thermal & storage guards.

### Milestones & Acceptance Criteria
- [ ] 4K 30/60fps hardware export completes reliably in background on supported devices without thermal OOM crashes.
- [ ] Bit-exact/visually verified template re-hydration across varying clip aspect ratios and durations.

---

## Phase 8: Firebase Authentication, Themes, Accessibility & Production Release
- **Status:** Planned
- **Priority:** P1 — High
- **Dependencies:** Phase 7

### Scope & Modules
- `:core:auth`: Optional Firebase Authentication (Google Sign-In via Credential Manager, Email/Password, Guest/Offline mode), optional Firestore preset/metadata backup with strict Security Rules, App Check integration.
- Full Theme & Workspace Customization (AMOLED Dark, Studio Neutral Dark, High-Contrast Light, Material You dynamic palettes, customizable panel layouts, left-handed timeline option).
- Macrobenchmark Baseline Profiles, LeakCanary zero-leak verification, TalkBack/accessibility audit, SoC matrix validation, Play Store / GitHub Release signing pipeline.

### Milestones & Acceptance Criteria
- [ ] 100% core editing & export parity when completely offline or signed out (Guest Mode).
- [ ] Zero P0/P1 crashes across device test matrix; Baseline Profile reducing frame jank by `>= 25%`.
- [ ] Signed reproducible release build (`v1.0.0`) published with verified checksums and release notes.
