# Privacy & Data Flow Map

This document maps every user data category processed by **MOTIONIX**, verifying strict local-first ownership, least-privilege permissions, and zero silent telemetry.

| Data Category | Storage / Processing Location | Network Transmission? | User Control |
| --- | --- | --- | --- |
| **Imported Video, Audio & Photos** | Read-only SAF / `PhotoPicker` URIs on user storage | **Never** (100% local decode & GPU render) | User grants access per item via system picker |
| **Projects, Edits, Keyframes, LUTs** | Local Room DB (`motionix.db`) + `autosave.json` | **Never** in core editing | Delete/export `.motionix` backup anytime |
| **Proxies, Thumbnails, Waveform Peaks** | App-private `cacheDir` | **Never** | One-tap Clear Cache in Settings (preserves sources!) |
| **Voiceover Recordings** | App-private `filesDir/voiceovers/` (only on Record tap) | **Never** | Requires just-in-time `RECORD_AUDIO` consent |
| **AI Studio Processing (Silence, Cuts, Reframe, Matting, Optical Flow)** | 100% on-device CPU/GPU | **Never** | Executed locally offline |
| **In-App Update Check & Download** | HTTPS GET to `api.github.com` / `raw.githubusercontent.com` | Reads public release JSON & signed APK only (sends zero user media or personal IDs) | Auto-check toggleable in Settings → Updates |
| **Optional Auth (Phase 11)** | Android Credential Manager / Firebase Auth (only if user signs in) | Auth token exchange only when user taps Sign In | Guest Mode is default with full editing parity |

## Permissions Declared in `AndroidManifest.xml`
- `INTERNET` / `ACCESS_NETWORK_STATE` — used exclusively for In-App Self-Update checks/downloads (and optional Phase 11 sign-in).
- `REQUEST_INSTALL_PACKAGES` — used solely when user confirms in-app APK installation from the Update Dialog.
- `RECORD_AUDIO` — requested at runtime *only* when user initiates Voiceover Recording.
- `POST_NOTIFICATIONS` / `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_DATA_SYNC` — used for reliable background 4K export progress notifications.
- `READ_MEDIA_VIDEO`, `READ_MEDIA_IMAGES`, `READ_MEDIA_AUDIO` (or `READ_EXTERNAL_STORAGE` <= API 32) — optional fallback alongside Android Photo Picker; **zero `MANAGE_EXTERNAL_STORAGE`**.
