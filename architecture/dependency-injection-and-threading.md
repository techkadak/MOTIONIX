# Dependency Injection & Multi-Thread Synchronization

## 1. Hilt Dependency Injection Scoping

MOTIONIX uses **Dagger Hilt** across all Kotlin/Android modules with strict lifecycle boundaries:

| Hilt Component | Scope | Bound Components |
| --- | --- | --- |
| `SingletonComponent` | `@Singleton` | `MotionixDatabase`, `UserPreferencesDataStore`, `AssetRepository`, `AuthGateway`, `ShaderRegistry`, `ModelPackManager`, `CoroutineDispatchers` |
| `ActivityRetainedComponent` | `@ActivityRetainedScoped` | Active studio `TimelineSessionCoordinator` (survives screen rotation) |
| `ViewModelComponent` | `@ViewModelScoped` | Feature use cases, `EditorStateReducer`, `ExportValidator` |
| `ServiceComponent` | `@ServiceScoped` | `ExportForegroundCoordinator`, `ProxyTranscodeWorker` |

### Coroutine Dispatcher Qualifiers

| Qualifier | Underlying Executor | Purpose |
| --- | --- | --- |
| `@MainDispatcher` | `Dispatchers.Main.immediate` | Compose state emission & surface lifecycle callbacks |
| `@DefaultDispatcher` | `Dispatchers.Default` | Timeline math, Bezier curve sampling, Undo diffing |
| `@IoDispatcher` | `Dispatchers.IO` | Room transactions, SAF URI reads, `.cube` parsing, model pack I/O |
| `@DecodeDispatcher` | Bounded thread pool (2–4 threads) | `MediaExtractor` / `MediaCodec` input feeding & thumbnail decode |

> **Dedicated Native / Real-Time Threads:** OpenGL ES (`RenderThread`) and Oboe audio (`AudioThread`) are **never** run on shared coroutine dispatchers because `EGLContext` is thread-affine and audio callbacks require real-time scheduling without GC pauses.

---

## 2. Thread Ownership & A/V Synchronization Architecture

```mermaid
flowchart LR
    UI["Main Thread\n(Jetpack Compose UI)"] -->|Immutable Commands| TL["Worker Thread\n(:engine:timeline)"]
    TL -->|Atomic RenderFramePlan| GL["Dedicated @RenderThread\n(EGLContext + GLES/Vulkan)"]
    TL -->|Atomic AudioMixPlan| AUD["Real-Time @AudioThread\n(Oboe C++ Callback)"]
    DEC["Decode Thread Pool\n(MediaCodec Hardware)"] -->|SurfaceTexture / OES| GL
    DEC -->|Lock-Free RingBuffer PCM| AUD
    AUD -->|Master Hardware Clock PTS| SYNC["A/V Sync Governor"]
    SYNC -->|Target PTS| GL
    SYNC -->|Playhead Tick ~60Hz| UI
```

### Synchronization Rules

1. **Audio-Master Clock During Playback:**
   - Hardware audio output frames consumed by Oboe advance the authoritative `masterClockUs`.
   - The `RenderThread` queries `masterClockUs` on every `Choreographer.FrameCallback` VSync tick and draws the corresponding interpolated video frame, keeping A/V lip-sync drift below **±15ms**.
2. **Scrub-Master Clock During Timeline Dragging:**
   - When the user drags the timeline playhead (`isScrubbing = true`), audio mutes or plays short 40ms scrub grains, and the scrub position becomes the master PTS driving priority keyframe/intra-frame decoding (`SEEK_CLOSEST_SYNC` preview -> exact `SEEK_CLOSEST` settle on touch up).
3. **Lock-Free Snapshot Swapping:**
   - `TimelineSnapshot` and `AudioMixPlan` are swapped via `AtomicReference` / lock-free double-buffering so the real-time `AudioThread` never acquires a mutex (`synchronized`) inside Oboe's `onAudioReady` callback.
4. **Surface & Context Loss Recovery:**
   - When the app backgrounds (`onStop`), the `SurfaceView` surface is destroyed while keeping the project timeline in memory; on `onStart`, `:engine:render` reattaches a new `EGLSurface` to the persistent offscreen texture/shader manager or cleanly rebuilds cached GL objects.
