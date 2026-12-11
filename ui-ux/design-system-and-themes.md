# Design System & Theme Specification

## 1. Studio Color Architecture

Video editing and color grading require **neutral, color-accurate backgrounds** so surrounding UI chrome does not skew the creator's perception of skin tones and LUT highlights.

| Token | Studio Neutral Dark (Default) | True AMOLED Black | High-Contrast Studio Light | Material You Dynamic |
| --- | --- | --- | --- | --- |
| `surfaceCanvas` | `#121316` | `#000000` | `#F4F5F7` | `colorScheme.background` |
| `surfacePanel` | `#1B1D22` | `#0B0C0E` | `#FFFFFF` | `colorScheme.surfaceContainer` |
| `surfaceElevated` | `#252830` | `#14161A` | `#E9ECF1` | `colorScheme.surfaceContainerHigh` |
| `accentPrimary` | `#4F8CFF` (Electric Cobalt) | `#5B95FF` | `#2563EB` | `colorScheme.primary` |
| `accentSecondary` | `#22D3EE` (Cyan Keyframe) | `#22D3EE` | `#0891B2` | `colorScheme.secondary` |
| `trackVideo` | `#2E4A7D` | `#243B66` | `#BFDBFE` | Harmonized Blue |
| `trackOverlay` | `#5B3B8C` | `#4A2F73` | `#DDD6FE` | Harmonized Violet |
| `trackAudio` | `#1E6B52` | `#16523F` | `#A7F3D0` | Harmonized Emerald |
| `trackText` | `#9A5A1E` | `#7A4616` | `#FDE68A` | Harmonized Amber |
| `trackAdjustment` | `#83385A` | `#662A46` | `#FBCFE8` | Harmonized Magenta |
| `errorDanger` | `#F43F5E` | `#FB7185` | `#DC2626` | `colorScheme.error` |

> **Preview Safe Isolation Rule:** Even when **Material You Dynamic Color** is enabled, the preview viewport backdrop around the video frame remains **neutral matte charcoal (`#0D0D0F`)** to preserve accurate color grading judgment.

---

## 2. Typography & Numeric Readability

- **UI Display & Body:** `Inter` / system `Roboto` with strict `fontFeatureSettings = "tnum"` (tabular numerals) for all timecodes (`00:01:24:18`), FPS readouts, dB meters, and keyframe coordinates so numbers never jitter while scrubbing.
- **Minimum Touch Targets:** `48.dp x 48.dp` minimum hitbox across timeline handles, transport buttons, and track mute/lock icons (expanding visual hitboxes with Compose `pointerInput` slop tuning).

---

## 3. Gesture & Haptic Interaction System

| Context | Gesture | Behavior | Haptic Feedback |
| --- | --- | --- | --- |
| **Timeline Viewport** | Horizontal Drag | Scroll timeline under centered playhead | Subtle tick on magnetic snap (`HapticFeedbackType.TextHandleMove`) |
| **Timeline Viewport** | Two-Finger Pinch | Smoothly scale pixels-per-second zoom (`10px/s` to `1200px/s`) | Micro tick at frame-grid threshold |
| **Clip Trim Handle** | Drag Left/Right Handle | Trim source In/Out or trigger Ripple shift | Crisp tick at adjacent clip edge snap |
| **Clip Body** | Long-Press + Drag | Reorder track / move in time / drop to overlay track | `LongPress` confirmation pulse |
| **Preview Monitor** | Drag / Pinch / Two-Finger Rotate | Direct spatial transform (Position X/Y, Scale, Rotation) with safe-zone snap guides | Tick at `0° / 90° / 180°` and center-axis lock |
| **Keyframe Diamond** | Tap / Drag | Select keyframe or adjust timing; opens curve preset sheet | Tick on selection |
