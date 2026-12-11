# MOTIONIX Documentation Hub

Welcome to the central engineering documentation index for **MOTIONIX** — an open-source, offline-first Android video editing, VFX, motion graphics, color grading, audio DSP, and AI creative studio.

---

## Documentation Navigation Map

| Section | Directory / Document | Purpose |
| --- | --- | --- |
| **Product Overview** | [`README.md`](../README.md) | Vision, complete capability overview, architecture summary, and onboarding |
| **Development Roadmap** | [`ROADMAP.md`](../ROADMAP.md) | Phase 0–8 milestones, dependencies, priorities, and acceptance criteria |
| **System Architecture** | [`architecture/`](../architecture/README.md) | Multi-module Clean Architecture, MVVM, Room/DataStore, Hilt & threading |
| **Feature Specifications** | [`features/`](../features/README.md) | 25 complete feature blueprints following a 10-point engineering rubric |
| **UI / UX Design** | [`ui-ux/`](../ui-ux/README.md) | Compose design tokens, Studio/AMOLED themes, gestures, and screen flows |
| **Video Engine** | [`video-engine/`](../video-engine/README.md) | Microsecond timeline data model, Media3, MediaCodec, proxy & FFmpeg boundary |
| **Rendering Engine** | [`rendering-engine/`](../rendering-engine/README.md) | OpenGL ES 3.0+ & Vulkan compute DAG, EGL contexts, FBO pools, thermals |
| **Motion Graphics** | [`motion-graphics/`](../motion-graphics/README.md) | Keyframe curves, motion paths, Lottie/SVG rasterization, particles |
| **Effects Library** | [`effects-library/`](../effects-library/README.md) | GLSL shader uniforms, VFX/filter DAG, adjustment layers, multi-pass budget |
| **Transitions** | [`transitions/`](../transitions/README.md) | Dual-texture GPU transition blending and paired equal-power audio crossfades |
| **Color Grading** | [`color-grading/`](../color-grading/README.md) | Color spaces, Lift/Gamma/Gain, RGB/HSL curves, `.cube` 3D LUTs & scopes |
| **Audio Engine** | [`audio-engine/`](../audio-engine/README.md) | Oboe/AudioTrack float32 bus, EQ, compressor, WSOLA pitch, ducking, waveforms |
| **AI Studio** | [`ai-studio/`](../ai-studio/README.md) | LiteRT/MediaPipe/Whisper ASR offline models, matting, optical flow, smart tools |
| **Firebase Integration** | [`firebase/`](../firebase/README.md) | Optional Firebase Auth, Credential Manager, rules, strict secret hygiene |
| **Export Engine** | [`export-engine/`](../export-engine/README.md) | Hardware `MediaCodecList` probing, zero-copy 4K60 Surface encode, Foreground Service |
| **Testing & QA** | [`testing/`](../testing/README.md) | Unit tests, golden-frame SSIM visual diffs, Macrobenchmarks, SoC test matrix |
| **Assets & Packs** | [`assets/`](../assets/README.md) | Bundled vs downloadable offline packs, fonts, LUTs, SFX, size budgets |
| **Screenshots** | [`screenshots/`](../screenshots/README.md) | Planned UI screenshot registry and visual guideline specs |

---

## Core Project Guides

- [**Licensing & Codec Compliance**](licensing-and-compliance.md) — Apache-2.0 rationale, Media3/FFmpeg LGPL/GPL isolation rules, and model/font licensing.
- [**Setup & Future Build Guide**](setup-and-build-guide.md) — JDK, Android SDK/NDK, CMake, local Firebase config, and GPU profiling setup for upcoming development.
- [**Domain Glossary**](glossary.md) — Standardized video, color science, audio DSP, and Android graphics terminology used across all specs.
