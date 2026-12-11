# MOTIONIX System Architecture

## 1. Architectural Pattern: Clean Architecture + MVVM + UDF

MOTIONIX combines **Modular Clean Architecture**, **MVVM** (`ViewModel` + immutable `StateFlow<UiState>`), and **Unidirectional Data Flow (UDF)** in **Jetpack Compose**, paired with dedicated real-time native media engines running on isolated render, decode, and audio threads.

```mermaid
flowchart TB
    subgraph UI["Presentation Layer (:app, :feature:*, :core:ui)"]
        Compose["Jetpack Compose Screens & Custom Canvas Timeline"]
        VM["Feature ViewModels (StateFlow + Intent Dispatch)"]
    end

    subgraph Domain["Domain & Orchestration Layer"]
        UseCases["Use Cases & Command Bus (Undo / Redo)"]
        TimelineEng[":engine:timeline (Immutable Graph & Timebase)"]
    end

    subgraph Data["Data & Auth Layer"]
        Repo["Project / Asset / Preset Repositories"]
        Room[":core:database (Room SQLite)"]
        DS[":core:datastore (Preferences Proto/DataStore)"]
        Auth[":core:auth (Firebase Auth Optional Adapter)"]
    end

    subgraph MediaEngines["Real-Time Media & Compute Layer"]
        Media[":engine:media (Media3 / MediaCodec / LGPL Demux)"]
        Render[":engine:render (EGL / OpenGL ES 3.0+ / Vulkan)"]
        Effects[":engine:effects (VFX / Transitions / Color / LUT)"]
        Anim[":engine:animation (Keyframes / Lottie / Text / Motion)"]
        Audio[":engine:audio (Oboe / Float32 Mixer / DSP)"]
        AI[":engine:ai (LiteRT / MediaPipe / Whisper ASR)"]
        Export[":engine:export (Zero-Copy Hardware 4K Export)"]
    end

    Compose -->|User Intents| VM
    VM -->|Render StateFlow| Compose
    VM --> UseCases
    UseCases --> TimelineEng
    UseCases --> Repo
    Repo --> Room
    Repo --> DS
    Repo --> Auth
    TimelineEng -->|Evaluation Plan at PTS| Render
    TimelineEng -->|Audio Graph at PTS| Audio
    Media -->|OES / HardwareBuffer Frames| Render
    Media -->|Decoded PCM Float32| Audio
    Anim -->|Evaluated Transforms & Vectors| Render
    Effects -->|Shader Passes & LUTs| Render
    AI -->|Masks, Optical Flow, Captions| TimelineEng
    AI -->|Matting Alpha Masks| Render
    Render -->|Preview Surface| Compose
    Export -->|Coordinates| TimelineEng
    Export -->|Offscreen Render| Render
    Export -->|Offline Audio Mix| Audio
```

---

## 2. Multi-Module Gradle Topology

| Module | Layer | Primary Responsibilities | Key Technologies |
| --- | --- | --- | --- |
| `:app` | App Shell | Single-Activity Compose host, Hilt `@HiltAndroidApp`, deep links, Foreground Export Service host | Kotlin, Jetpack Compose Navigation, Hilt |
| `:core:common` | Core | Dispatchers, `Result`/`AppError` wrappers, microsecond time utilities, safe file/URI helpers | Kotlin Coroutines, Pure Kotlin |
| `:core:model` | Core | Pure domain models (`Project`, `Track`, `Clip`, `Keyframe`, `EffectNode`, `LutSpec`, `ExportProfile`) | Kotlin Serialization |
| `:core:database` | Data | Room entities, DAOs, migrations, autosave transaction log, peak cache metadata | Room SQLite, KSP |
| `:core:datastore` | Data | Theme choice, workspace layout, preview resolution cap, onboarding flags | Jetpack DataStore |
| `:core:auth` | Data/Auth | `AuthGateway` interface + Firebase Auth / Credential Manager implementation + No-op FOSS stub | Firebase Auth, Credential Manager |
| `:core:ui` | UI | Material 3 themes (AMOLED/Dark/Light/Material You), shared sliders, color wheels, curves UI | Jetpack Compose, Canvas |
| `:engine:timeline` | Engine | Immutable timeline state machine, Ripple/Insert/Slip/Slide commands, Undo/Redo history, snapping | Pure Kotlin |
| `:engine:media` | Engine | Media3 playback controller, `MediaCodec` decoder pool, proxy transcoding, thumbnail & waveform extraction, FFmpeg LGPL boundary | Media3, MediaCodec, JNI |
| `:engine:render` | Engine | Shared `EGLContext`, offscreen FBO ping-pong DAG, Vulkan compute bridge, thermal/resolution scaler | OpenGL ES 3.0+, Vulkan, EGL |
| `:engine:effects` | Engine | VFX shaders, Cinematic Filters, Dual-Texture Transitions, Color Grading, `.cube` 3D LUTs, Masks, Chroma Key | GLSL ES 3.0, SPIR-V |
| `:engine:animation` | Engine | Property keyframe evaluator, Bezier/Spring curves, Motion paths, Lottie/SVG texture bridge, Kinetic text rasterizer | Kotlin, Skia/Canvas, Lottie |
| `:engine:audio` | Engine | Float32 audio bus, Oboe native mixer, 5-band EQ, Compressor, WSOLA pitch preserve, Auto-Ducking, Beat detection | C++20, Google Oboe, NEON |
| `:engine:ai` | Engine | On-device ML inference runtime, offline model pack manager, Whisper ASR, Selfie/Object Matting, Optical Flow | LiteRT/TFLite, MediaPipe, NDK |
| `:engine:export` | Engine | `MediaCodecList` 4K/HDR hardware capability probe, zero-copy `InputSurface` encoder loop, `MediaMuxer`, WorkManager | MediaCodec, EGLSurface, WorkManager |
| `:feature:dashboard` | Feature | Project library, templates hub, storage cleanup, relink prompts | Compose, Hilt |
| `:feature:editor` | Feature | Studio workspace: preview monitor, multitrack timeline canvas, contextual toolsheets, keyframe curve editor | Compose, Custom Layout |
| `:feature:aistudio` | Feature | AI Studio workspace: Auto-Captions, Background Removal, Auto-Reframe, Smart Cut, Model Packs | Compose, `:engine:ai` |
| `:feature:photo` | Feature | Integrated non-destructive photo/thumbnail editor reusing `:engine:render` & `:engine:effects` | Compose, `:engine:render` |
| `:feature:export` | Feature | Export configuration sheet, bitrate/4K warnings, live background render progress UI | Compose, `:engine:export` |
| `:feature:settings` | Feature | Themes, workspace customization, offline cache manager, Firebase account & privacy center | Compose, `:core:auth` |

---

## 3. How Modules Communicate With One Another

MOTIONIX enforces **strict acyclic module dependency rules**:

1. **Interface Inversion Across Layers:**
   - `:feature:*` modules **never** directly instantiate `MediaCodec`, `EGLContext`, or `RoomDatabase`. Instead, they invoke domain repositories and engine controllers exposed via `:core:common` / `:engine:*` public Kotlin interfaces bound by Hilt.
   - `:engine:timeline` contains **zero Android framework imports**, enabling fast JVM unit testing of all trim, split, ripple, and keyframe evaluation rules.
2. **State & Event Communication Channels:**
   - **UI -> Engine (Commands):** User gestures emit typed `EditorCommand` objects (e.g., `TrimClipCommand`, `AddKeyframeCommand`, `ApplyLutCommand`) executed through a centralized `TimelineCommandProcessor` which updates an immutable `StateFlow<TimelineSnapshot>` and pushes an inverse patch onto the Undo/Redo stack.
   - **Timeline -> Render/Audio (Frame Evaluation Plan):** Given any `playheadUs: Long`, `TimelineEvaluator` produces a lightweight immutable `RenderFramePlan` (ordered active clips, source mapped PTS after speed ramping, interpolated transforms, active transitions, adjustment layers, masks, shader uniforms) and `AudioMixPlan`.
   - **Render -> Compose UI (Zero-Copy Surface Binding):** `:feature:editor` hosts an `AndroidView` wrapping a `SurfaceView` / `TextureView` whose `Surface` is handed directly to `:engine:render` (`EGLWindowSurface`). Compose never handles decoded video `Bitmap` frames during playback.
   - **Background Jobs (Progress Flows):** Long-running tasks (proxy generation, AI transcription, 4K export) emit `Flow<JobProgress>` updates persisted in Room / WorkManager so UI survives configuration changes and app backgrounding.

---

## 4. End-to-End Frame Lifecycle (Decode → Render → Preview / Export)

```mermaid
sequenceDiagram
    participant Clock as Master AV Clock
    participant Timeline as :engine:timeline
    participant Media as :engine:media (Decoder Pool)
    participant Render as :engine:render (EGL/GL/Vulkan)
    participant Display as Preview Surface / MediaCodec Encoder

    Clock->>Timeline: Request evaluation at T_us
    Timeline-->>Render: RenderFramePlan(activeClips, speedMappedPTS, keyframes, effects, masks)
    Render->>Media: Ensure frame decoded for Clip A @ PTS_A, Clip B @ PTS_B
    Media-->>Render: Signal SurfaceTexture.onFrameAvailable (OES Texture IDs)
    Render->>Render: Pass 1: OES -> RGBA FBO + Transform/Crop/Mask/ChromaKey
    Render->>Render: Pass 2: Color Grading + 3D LUT + Clip VFX
    Render->>Render: Pass 3: Dual-Input Transition Blend (if active)
    Render->>Render: Pass 4: Composite Track Stack + Text/Lottie + Adjustment Layers
    Render->>Display: eglSwapBuffers() to Preview Window OR MediaCodec InputSurface
```
