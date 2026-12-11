---
name: Bug Report
about: Report a crash, rendering glitch, timeline sync bug, export failure, or unexpected behavior in MOTIONIX.
title: "[Bug]: "
labels: ["bug", "triage"]
assignees: []
---

## Bug Summary
A clear and concise description of what went wrong.

## Component / Subsystem
Check the affected area:
- [ ] Multitrack Timeline / Core Editing
- [ ] GPU Render Pipeline / OpenGL ES / Vulkan
- [ ] VFX Effects / Filters / Transitions
- [ ] Color Grading / LUTs / Scopes
- [ ] Audio Engine / DSP / Sync
- [ ] Keyframes / Motion Graphics / Text
- [ ] AI Studio / Captions / Background Removal / Optical Flow
- [ ] Export Engine (1080p / 4K / MediaCodec)
- [ ] Photo Editor
- [ ] Project Management / Room DB / Autosave
- [ ] Firebase Auth / Offline Mode
- [ ] UI / Compose / Themes

## Steps to Reproduce
1. Create or open a project with...
2. Add clip(s) of format/resolution...
3. Apply action/effect...
4. Observe crash / visual artifact / wrong output.

## Expected Behavior
What should have happened instead.

## Device & Media Environment
- **MOTIONIX Version / Commit:** (e.g., `main @ abc1234` or `v1.0.0`)
- **Android Version:** (e.g., `Android 14 / API 34`)
- **Device Model & SoC / GPU:** (e.g., `Pixel 8 / Tensor G3 / Mali-G715`, `Snapdragon 8 Gen 2 / Adreno 740`)
- **Source Media Specs:** (Resolution, FPS, Codec e.g. `4K 60fps HEVC 10-bit`, Bitrate, Container `.mp4`/`.mov`)
- **Export Settings (if applicable):** (Codec, Resolution, FPS, Bitrate)

## Logs / Screenshots / Traces
Paste relevant `logcat` excerpts (redacting any personal filenames/tokens), Shader compile errors, or screenshots.
