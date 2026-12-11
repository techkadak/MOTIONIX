# Feature Specification: Privacy, Scoped Storage & Security Controls

## 1. Feature Name
Privacy, Scoped Storage Compliance & Application Security Controls

## 2. Purpose
Ensure users maintain absolute ownership and confidentiality over their raw footage, voiceovers, projects, and optional credentials through strict Android Scoped Storage compliance, zero silent telemetry, hardened file parsers, and transparent security controls.

## 3. Complete Functionality
- **Zero Unnecessary Permissions:** Uses Android `PhotoPicker` / Storage Access Framework (`ACTION_OPEN_DOCUMENT`) + `MediaStore` scoped APIs — never requesting broad `MANAGE_EXTERNAL_STORAGE`. Microphone permission (`RECORD_AUDIO`) is requested *only* just-in-time when tapping Voiceover Record; notification permission (`POST_NOTIFICATIONS`) *only* when starting background export/AI download.
- **Zero Telemetry by Default:** Zero hidden analytics trackers, ad SDKs, or device fingerprinting; optional diagnostic crash export strictly strips file paths, project titles, and media URIs.
- **Hardened Import Sandbox:** Strict canonical path validation (Zip Slip prevention), max entry size caps, and header bounds checks on `.mnx` project backups, `.mnx-template` packages, `.cube` LUTs, `.srt`/`.vtt` subtitles, and `.svg`/Lottie files.
- **Secrets & Token Protection:** Hardware-backed Android Keystore / Encrypted storage for any local auth tokens; zero hardcoded API keys or Firebase credentials in source code.
- **In-App Privacy Dashboard:** Centralized `Settings -> Privacy & Data` panel showing granted permissions, local cache footprint, offline AI verification status, and one-tap **Wipe App Cache & Logs**.

## 4. User Interaction
- Users immediately edit imported videos/photos via Android's native privacy-preserving Photo Picker without granting blanket filesystem access.
- Users can inspect or clear all temporary caches, exported logs, or optional Firebase session tokens cleanly inside `Settings -> Privacy & Data`.

## 5. UI Requirements
- Clear just-in-time permission rationale dialogs explaining *why* microphone or notification access is requested.
- Privacy Dashboard displaying explicit local-only guarantees and open-source license attributions.

## 6. Technical Implementation
- Implemented across `:core:common`, `:core:auth`, `:core:database`, and native JNI boundary wrappers adhering strictly to [`SECURITY.md`](../SECURITY.md) and [`firebase/auth-and-security-architecture.md`](../firebase/auth-and-security-architecture.md).
- Native C++ decoders, audio DSP, and optical flow enforce integer-overflow guards before buffer allocations (`checked_mul(width, height, 4)`).

## 7. Dependencies
- `:core:common` (safe canonical zip/file readers, PII log redactor)
- `:core:auth` (optional encrypted session lifecycle)
- `:feature:settings`

## 8. Performance Considerations
- Streaming buffer bounds checks add negligible CPU overhead (`< 0.1ms` on import) while eliminating OOM/buffer-overflow crash vectors.

## 9. Testing Requirements
- **Unit & Fuzz Tests:** Path traversal (`../../etc/passwd`) zip-slip tests on `.mnx` importer; malformed `.cube` & `.srt` fuzz inputs; PII scrubber regex verification on crash reports.
- **CI Security Gate:** Automated repo secret scan in [`.github/workflows/repo-validation.yml`](../.github/workflows/repo-validation.yml).

## 10. Completion Criteria
- [ ] Zero `MANAGE_EXTERNAL_STORAGE` or background location/contact permissions declared in Manifest.
- [ ] All import parsers reject malformed/traversal inputs safely without crashes.
- [ ] Zero third-party ad/tracker SDKs or hardcoded secrets anywhere in repository.
