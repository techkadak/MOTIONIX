# Test Strategy, Visual Verification & Device Matrix

## 1. Automated Testing Pyramid

| Layer | Scope | Tooling | Target Coverage / SLA |
| --- | --- | --- | --- |
| **JVM Unit Tests** | Timeline mutations (split, trim, ripple, slip, slide), undo/redo, Bezier & speed-ramp math, `.cube` LUT parser, subtitle `.srt`/`.vtt` parser, Room DAOs (Robolectric/In-memory) | JUnit 5, MockK, Kotlinx Coroutines Test, Turbine | `>= 90%` branch coverage on `:engine:timeline` & parsers |
| **Compose UI Tests** | Dashboard project flows, editor tool docks, timeline selection state, export sheet validation, theme switching | Compose `createComposeRule`, Semantics matchers | Critical user journeys + accessibility labels |
| **GPU Golden-Frame Visual Tests** | Deterministic verification of GLSL VFX shaders, 3D LUTs, Chroma Key, Transitions, Text/Mask compositing against reference PNGs | Instrumented AndroidTest + Offscreen `EGLSurface` + **SSIM (`>= 0.985`) / PSNR** pixel comparison | Catches Adreno vs Mali precision drift |
| **End-to-End Export & Sync Tests** | Short multi-clip timeline rendered via `MediaCodec`, verified with `MediaMetadataRetriever` (duration, resolution, FPS, audio peak energy at expected timestamp) | Instrumented Test on physical/CI hardware | Zero crashes, exact duration `±1 frame` |
| **Performance & Memory Profiling** | Timeline scrub frame time (`JankyFrames`), cold startup time, GL/Surface/Bitmap leak detection | Jetpack Macrobenchmark + Baseline Profiles + LeakCanary | `< 16.6ms` 95th-percentile UI frame time during 10-track scroll |

---

## 2. Target SoC & GPU Compatibility Matrix

Real-world Android GPU drivers differ significantly in GLSL precision (`mediump` vs `highp` sampler artifacts), `MediaCodec` surface color formats, and concurrent decoder ceilings:

| Tier | Representative SoCs / GPUs | Validation Focus |
| --- | --- | --- |
| **Flagship** | Snapdragon 8 Gen 2/3/Elite (Adreno 740/750/830), Dimensity 9300/9400 (Immortalis-G720/G925), Tensor G3/G4 (Mali-G715) | `4K 60fps` HEVC/10-bit export, Vulkan Optical Flow, multi-layer `RGBA16F` FBO chains |
| **Upper Mid-Range** | Snapdragon 7+ Gen 2/3, Dimensity 8200/8300, Exynos 1480 (Xclipse) | `4K 30fps` & `1080p 60fps` real-time scrub, AI Background Removal `>= 24fps` preview |
| **Budget / Baseline (`minSdk 26`)** | Snapdragon 680 / Helio G85 / G99 (Adreno 610 / Mali-G57) | Automatic proxy prompt, graceful `540p`/`720p` preview downscale, `RGBA8` fallback, max decoder pool <= 4 recovery |
