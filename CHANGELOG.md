# Changelog

All notable changes to **MOTIONIX** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [Unreleased]

### Added
- **Complete 13-Module Android Studio & Gradle Project (`com.motionix.studio`):** `:app`, `:core:common`, `:core:projectmodel`, `:core:database`, `:core:storage`, `:core:designsystem`, `:core:auth`, `:core:updater`, `:engine:timeline`, `:engine:media`, `:engine:rendering`, `:engine:audio`, `:engine:ai`.
- **15 Full Studio UI Themes + Custom Typography:** Cyberpunk 2099, Studio Neutral, AMOLED Obsidian, Studio Daylight, Liquid Glass Pro, Holographic Prism, Synthwave 84, Neon Arcade, Paper & Ink, Cinema Gold, Emerald Pro, Sunset Kodak, Arctic Frost, Lavender Bloom, and Director Cut — backed by 16 bundled SIL OFL fonts and 5 Navigation Bar Styles.
- **Direct In-App Self-Updater (`:core:updater`):** Dual-channel GitHub Releases + `releases/current.json` checker, animated What's New dialog, streaming APK downloader, and `FileProvider` in-app installer.
- **About MOTIONIX:** Dedicated creator attribution honoring **Rohit Saini**, Apache-2.0 license summary, and real `MediaCodecList` device codec diagnostics.
- **Core Video, Audio, Render, AI & Export Engines:** Microsecond immutable timeline with 120-step Undo/Redo, OpenGL ES 3.0+ multi-pass compositor (`19` GLSL VFX shaders, `16` dual-input transitions, `11` blend modes, `12` bundled `33x33x33` `.cube` LUTs, RGB scopes, SDF masks, YCbCr chroma key), 48kHz float32 audio DSP (`5-band EQ`, compressor, reverb, auto-ducking, WSOLA, voiceover recorder, `10` bundled SFX), on-device AI studio tools, companion Photo Editor, `6` editable templates, and hardware-probed `MediaCodec` + `MediaMuxer` Foreground Service export.
- **Automated CI Workflows:** Added Android Debug Build & Unit Tests (`build-apk.yml`) and Signed GitHub Release + `current.json` publisher (`release.yml`).

### Foundation (Initial Release Preparation)
- **Repository Foundation:** Initialized public `techkadak/MOTIONIX` repository with Apache License 2.0 ([`LICENSE`](LICENSE)), [`SECURITY.md`](SECURITY.md), [`CONTRIBUTING.md`](CONTRIBUTING.md), [`CODE_OF_CONDUCT.md`](CODE_OF_CONDUCT.md), and comprehensive Android/NDK/Firebase [`.gitignore`](.gitignore).
- **Product Documentation ([`README.md`](README.md)):** Complete overview of product vision, 25 major capabilities, architecture, roadmap, licensing rationale, and future build instructions.
- **Technical Architecture ([`architecture/`](architecture/)):** Full multi-module Gradle & Clean Architecture specification, Room/DataStore persistence schema, Hilt DI & multi-thread frame/audio synchronization contracts.
- **Complete Feature Specifications ([`features/`](features/)):** 25 detailed feature specification files covering every core, VFX, color, audio, AI, photo, offline, export, auth, theme, and security capability with 10 standardized sections per feature.
- **Subsystem Engineering Specs:** Dedicated technical specifications across [`ui-ux/`](ui-ux/), [`video-engine/`](video-engine/), [`rendering-engine/`](rendering-engine/), [`motion-graphics/`](motion-graphics/), [`effects-library/`](effects-library/), [`transitions/`](transitions/), [`color-grading/`](color-grading/), [`audio-engine/`](audio-engine/), [`ai-studio/`](ai-studio/), [`firebase/`](firebase/), [`export-engine/`](export-engine/), [`testing/`](testing/), [`assets/`](assets/), [`screenshots/`](screenshots/), and [`docs/`](docs/).
- **Roadmap ([`ROADMAP.md`](ROADMAP.md)):** Phase 0–8 execution plan with dependencies, priorities, milestones, and acceptance criteria.
- **GitHub Automation & Governance:** Issue templates (bug report, feature request, documentation issue), pull request template, and CI repository validation workflow ([`.github/workflows/repo-validation.yml`](.github/workflows/repo-validation.yml)).
