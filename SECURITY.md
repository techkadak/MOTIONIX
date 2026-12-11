# Security Policy

## Project Security Philosophy

**MOTIONIX** is designed from the ground up as an **offline-first, privacy-respecting** video editing and AI creative studio for Android. Users trust a video editor with deeply personal media (raw camera footage, voiceovers, photos, unpublished creative work). Protecting user media, local project files, GPU/native memory boundaries, and optional cloud credentials is a core architectural requirement.

---

## Supported Versions

During the active specification and pre-release development phase (`0.x`), security fixes and policy updates apply directly to the `main` branch.

| Version / Branch | Security Support | Notes |
| --- | --- | --- |
| `main` (Specification & Active Dev) | Supported | Primary branch for documentation and upcoming builds |
| Future `1.x` Production Releases | Supported | Critical security & native crash patches backported |
| Archived `< 1.0` Pre-releases | Unsupported | Upgrade to latest release |

---

## Reporting a Vulnerability

**Please do NOT report security vulnerabilities through public GitHub issues, pull requests, or discussions.**

If you discover a vulnerability in MOTIONIX (such as native JNI/FFmpeg memory corruption, insecure local storage, path traversal in project/LUT import, Firebase rule bypass, or credential exposure):

1. **Use GitHub Private Vulnerability Reporting (Preferred):**
   Navigate to **Security → Advisories → Report a vulnerability** in the `techkadak/MOTIONIX` repository.
2. **Include Detailed Reproduction Information:**
   - Affected component/module (e.g., `:engine:media`, `:engine:render`, `:core:auth`, `.cube` parser, project archive importer).
   - Android OS version, ABI (`arm64-v8a`, `armeabi-v7a`), and GPU/SoC if native/driver related.
   - Proof-of-concept file, minimal reproduction steps, or stack trace (without uploading real personal media).
   - Potential security impact and suggested remediation if known.
3. **Response Timeline:**
   - Initial acknowledgment target: within **72 hours**.
   - Triage & severity classification (CVSS-aligned): within **7 days**.
   - Coordinated disclosure after patch verification.

---

## Core Security & Privacy Controls

### 1. Secrets & Credentials Hygiene
- **Zero Secrets in Source Control:** API keys, Firebase `google-services.json`, OAuth client secrets, keystores (`*.jks`, `*.keystore`), and signing passwords **must never** be committed to Git. See [`.gitignore`](.gitignore) and [`.github/workflows/repo-validation.yml`](.github/workflows/repo-validation.yml).
- **Local Developer Configuration:** Firebase client configuration and release signing keys are supplied locally at build time or via encrypted CI secrets, never embedded in code literals.

### 2. Local-First Media & Scoped Storage
- MOTIONIX complies strictly with Android **Scoped Storage** (`MediaStore` APIs and Storage Access Framework `ACTION_OPEN_DOCUMENT` / `PhotoPicker`), avoiding broad `MANAGE_EXTERNAL_STORAGE` permissions.
- Media edits are **non-destructive**: source files in user storage are opened read-only; proxies, thumbnails, render caches, and autosave databases reside in app-private storage (`Context.filesDir` / `Context.cacheDir`).

### 3. Import Parsing Hardening (Zip Slip, XXE, Shader/LUT Sanitization)
- **Project Archive / Template Importer (`.mnx` / `.zip`):** Must enforce canonical path validation to prevent **Zip Slip** directory traversal and impose decompression size/entry limits to prevent zip bombs.
- **Subtitle & LUT Parsers (`.srt`, `.vtt`, `.ass`, `.cube`):** Strict line-length, table-dimension (`LUT_3D_SIZE <= 65`), and UTF-8 bounds checking before GPU texture upload.
- **SVG / Lottie Assets:** Disallow external network fetches (`http://` / `file://` entity resolution) during vector parsing.

### 4. Native Memory Safety (JNI / NDK / Media / GLSL)
- Native bridges (C++/NDK for audio DSP, native codecs, or optical flow) must validate array bounds, frame dimensions, stride alignment, and integer overflow before buffer allocation (`width * height * 4` overflow guards).
- All GLSL shaders compiled on device must come from verified bundled assets or validated deterministic templates — never arbitrary unsanitized user scripts.

### 5. Firebase Authentication & Optional Sync
- Authentication is **strictly optional**; all core editing, VFX, LUTs, audio tools, and offline AI features work without logging in.
- Tokens and session state are handled through official Firebase Auth / Android Credential Manager APIs and stored in hardware-backed Android Keystore / Encrypted storage where applicable.
- See [`firebase/auth-and-security-architecture.md`](firebase/auth-and-security-architecture.md) and [`features/25-privacy-and-security.md`](features/25-privacy-and-security.md) for the complete threat model and implementation controls.
