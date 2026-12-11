# Architecture Documentation

This directory defines the complete software architecture for **MOTIONIX**, engineered for **real-time 60fps mobile editing**, **zero-copy GPU frame pipelines**, **deterministic timeline state**, and **strict offline-first reliability**.

## Documents in This Directory

| Document | Focus |
| --- | --- |
| [**System Architecture**](system-architecture.md) | Multi-module Gradle topology, Clean Architecture + MVVM + UDF, inter-module contracts, and end-to-end data/frame flow |
| [**Data Persistence**](data-persistence.md) | Room database schema, DataStore user settings, JSON project bundle serialization, crash-recovery transaction logs, and URI permissions |
| [**DI & Threading Model**](dependency-injection-and-threading.md) | Hilt scoping, custom coroutine dispatchers, lock-free audio/render thread ownership, and A/V clock synchronization |

## Core Architectural Pillars

1. **Multi-Module Isolation:** Clear separation between Compose UI features (`:feature:*`), shared domain/data infrastructure (`:core:*`), and native/GPU media engines (`:engine:*`).
2. **Immutable Timeline Snapshot:** Editing commands produce atomic immutable `TimelineSnapshot` revisions driving both Compose UI previews and the GPU/Audio evaluation graphs without race conditions.
3. **Zero-Copy Hardware Pipelines:** Video frames stay in GPU memory (`MediaCodec` -> `SurfaceTexture` OES -> OpenGL ES / Vulkan FBOs -> `MediaCodec InputSurface` on export) without CPU pixel round-trips whenever possible.
4. **Offline-First & Auth-Optional:** Core media, persistence, AI model packs, and export execute completely locally; Firebase Authentication is cleanly decoupled behind `:core:auth`.
