# MOTIONIX Release Checklist

Verify every gate before tagging a production release (`git tag vX.Y.Z && git push origin vX.Y.Z`):

1. **Build & Automated Verification**
   - [ ] Clean checkout builds via `./gradlew assembleDebug assembleRelease` without errors.
   - [ ] All JVM unit tests pass (`./gradlew testDebugUnitTest`).
   - [ ] Repository validation workflow ([`.github/workflows/repo-validation.yml`](../.github/workflows/repo-validation.yml)) passes with zero secret findings.
2. **Core Editing & Preview/Export Parity**
   - [ ] MVP acceptance test verified: create project without login, import video/image/audio, trim/split/ripple, overlay track, animated text, effects/transitions, keyframes, save/reopen, export clean playable MP4 without watermark.
   - [ ] Hardware probing disables unsupported resolutions/codecs cleanly instead of crashing.
   - [ ] Output video validated by `MediaMetadataRetriever` (non-zero size, expected dimensions, duration, audio stream).
3. **Themes, Self-Update & Credits**
   - [ ] All 15 Full UI Themes switch cleanly with legible contrast and color-neutral preview surround option.
   - [ ] In-app self-updater detects newer version from `releases/current.json` / GitHub Releases, displays What's New dialog, downloads APK, and invokes `FileProvider` install intent cleanly.
   - [ ] **About MOTIONIX** displays creator credit to **Rohit Saini**, accurate version/build diagnostics, and open-source notices.
4. **Signing & Secrets Safety**
   - [ ] Release APK signed consistently with the stable owner upload keystore via GitHub Secrets (`MOTIONIX_KEYSTORE_*`), never committed to Git.
   - [ ] `releases/current.json` updated cleanly with matching `version`, `versionCode`, `apkUrl`, and `notes`.
5. **Documentation & SBOM**
   - [ ] [`CHANGELOG.md`](../CHANGELOG.md) and [`docs/feature-status.md`](feature-status.md) reflect exact verified status.
   - [ ] Third-party notices ([`NOTICE`](../NOTICE) and [`docs/third-party-licenses.md`](third-party-licenses.md)) match active Gradle dependencies.
