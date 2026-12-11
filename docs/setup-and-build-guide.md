# Setup & Future Build Guide

> **Note:** MOTIONIX is currently in **Phase 0 (Specification & Repository Foundation)**. No Android Gradle files exist yet until the Master Build Specification is imported. This guide defines the exact toolchain standards contributors and maintainers should prepare for Phase 1+.

---

## 1. Prerequisites & Toolchain Standards

| Tool / SDK | Target Standard | Notes |
| --- | --- | --- |
| **JDK** | Java 17 or Java 21 (LTS) | Required by Android Gradle Plugin 8.x+ |
| **Android Studio** | Ladybug / Meerkat or newer | Compose Preview & Layout Inspector support |
| **Android SDK** | `compileSdk 35`, `targetSdk 35`, `minSdk 26` | API 26+ covers 95%+ active devices with hardware `MediaCodec`, Vulkan 1.0/GLES 3.0+, and Scoped Storage stability |
| **Android NDK** | NDK r26d / r27 (LTS) | Required for Oboe audio DSP, JNI render bridges, and native AI/optical flow modules |
| **CMake & Ninja** | CMake 3.22.1+ | Native C++20 compilation for `arm64-v8a` and `armeabi-v7a` |
| **Git & Git LFS** | Git 2.40+ | Standard Git workflows (large media binaries stay outside Git) |

---

## 2. Repository Validation (Available Now)

Even during Phase 0, contributors can run the exact documentation and security validation checks used in CI:

```bash
# Clone the repository
git clone https://github.com/techkadak/MOTIONIX.git
cd MOTIONIX

# Verify zero untracked secrets and inspect repository structure
git status
```

CI automatically validates on every push and pull request via [`.github/workflows/repo-validation.yml`](../.github/workflows/repo-validation.yml):
1. Required root governance files & 17 subsystem folders exist.
2. All feature specs in `features/` implement all 10 mandatory engineering sections.
3. Every relative Markdown link resolves to a valid repository file.
4. YAML templates & workflows parse cleanly.
5. Zero secrets, keystores, or Firebase credentials exist in tracked files.

---

## 3. Planned Android Build Setup (Phase 1+)

Once the Gradle codebase is initialized from the Master Build Specification:

1. **Configure Local SDK Paths (`local.properties`, gitignored):**
   ```properties
   sdk.dir=/path/to/Android/Sdk
   ndk.dir=/path/to/Android/Sdk/ndk/27.0.12077973
   ```
2. **Optional Firebase Configuration (`google-services.json`, gitignored):**
   - Place your Firebase project's `app/google-services.json` locally only if building with Firebase Auth enabled.
   - Offline/FOSS build variants (`fossDebug`, `fossRelease`) will compile cleanly without Firebase credentials via build-flavor DI separation (see [`firebase/auth-and-security-architecture.md`](../firebase/auth-and-security-architecture.md)).
3. **Build & Test Commands (Planned Gradle Tasks):**
   ```bash
   ./gradlew assembleDebug
   ./gradlew testDebugUnitTest
   ./gradlew connectedDebugAndroidTest
   ```

---

## 4. Recommended Graphics & Video Profiling Tools

- **Android GPU Inspector (AGI):** Frame capture and GLES/Vulkan shader pass latency profiling.
- **RenderDoc (Android):** Single-frame FBO inspection for transitions, masks, and 3D LUT sampling verification.
- **Perfetto System Profiler:** Timeline scrub frame pacing, MediaCodec decoder queue stalls, and audio buffer underrun diagnostics.
- **LeakCanary:** Automated detection of leaked `Surface`, `Bitmap`, `EGLSurface`, and `ViewModel` references.
