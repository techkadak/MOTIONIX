# Third-Party Licenses & Software Bill of Materials (SBOM)

MOTIONIX is licensed under **Apache License 2.0** ([`LICENSE`](../LICENSE)). Every dependency and creative asset included in the build must satisfy permissive or explicitly documented open-source licensing.

## 1. Library & SDK Dependency Inventory

| Dependency | Version | License | Purpose |
| --- | --- | --- | --- |
| Kotlin Standard Library & Coroutines | `2.0.20` / `1.9.0` | Apache-2.0 | Language runtime, structured concurrency, Flows |
| Kotlinx Serialization JSON | `1.6.3` | Apache-2.0 | `.motionix` manifest, templates, updater JSON parsing |
| AndroidX Core KTX, Activity, Lifecycle, Navigation | BOM / `2.8.x` | Apache-2.0 | Android Jetpack lifecycle & single-activity navigation |
| Jetpack Compose & Material 3 | `2024.09.03` (`1.3.0`) | Apache-2.0 | Declarative UI, custom Canvas timeline, 15 Studio themes |
| Dagger Hilt & Hilt Navigation Compose | `2.52` / `1.2.0` | Apache-2.0 | Compile-time Dependency Injection |
| AndroidX Room (`room-runtime`, `room-ktx`) | `2.6.1` | Apache-2.0 | Local SQLite WAL project & recovery database |
| AndroidX DataStore Preferences | `1.1.1` | Apache-2.0 | Theme, workspace & updater preferences |
| AndroidX WorkManager | `2.9.1` | Apache-2.0 | Background proxy & export reliability |
| AndroidX Media3 (`exoplayer`, `common`) | `1.4.1` | Apache-2.0 | Media playback foundation & audio/video preview assistance |
| Square OkHttp | `4.12.0` | Apache-2.0 | GitHub Releases & `current.json` self-updater client |
| Coil Compose | `2.7.0` | Apache-2.0 | Asynchronous thumbnail & photo preview loading |
| Airbnb Lottie Compose | `6.5.2` | Apache-2.0 | Vector motion graphics & template animations |
| AndroidX Credentials & Google ID (Phase 11 optional) | `1.3.0` / `1.1.1` | Apache-2.0 | Credential Manager sign-in abstraction |
| Firebase Auth BoM (Phase 11, only when `google-services.json` present) | `33.5.1` | Apache-2.0 | Optional cloud authentication adapter |
| JUnit 4 / MockK / Turbine | `4.13.2` / `1.13.12` / `1.1.0` | EPL-1.0 / Apache-2.0 | JVM unit & Flow testing |

---

## 2. Codec & Native Media Policy

- **No GPL Copyleft Codecs:** MOTIONIX does **not** bundle `libx264`, `libx265`, or GPL builds of FFmpeg. All hardware video/audio decoding and encoding uses Android OS platform `MediaCodec` + `MediaExtractor` + `MediaMuxer` + `Media3`.
- **On-Device AI Algorithms:** Silence detection, scene cut detection, beat detection, optical flow block-matching, subject matting, and `TextToSpeech` run via self-contained Kotlin/OpenGL ES/Android SDK pipelines with zero proprietary SDK lock-in.

---

## 3. Bundled Creative Assets Manifest

| Asset Type | Location | License | Source / Provenance |
| --- | --- | --- | --- |
| Typography Families | `app/src/main/assets/fonts/` | SIL OFL 1.1 / Apache-2.0 | Verified Google Fonts open-source families + bundled font notices |
| 3D `.cube` LUTs | `app/src/main/assets/luts/` | Apache-2.0 | Procedurally generated original MOTIONIX mathematical color transforms |
| Sound Effects (`.wav`) | `app/src/main/assets/sfx/` | Apache-2.0 / CC0 | Procedurally synthesized offline PCM audio waveforms |
| GLSL Shaders | `engine/rendering/` | Apache-2.0 | Original `#version 300 es` shaders written for MOTIONIX |
| Templates | `app/src/main/assets/templates/` | Apache-2.0 | Original JSON project templates with editable placeholders |
