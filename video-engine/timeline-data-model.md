# Custom Timeline Engine & Data Model

## 1. Precision Timebase & Graph Hierarchy

All timeline timestamps and durations use **64-bit signed integer microseconds (`Long`)** (`1 second = 1_000_000L us`). Frame snapping converts timestamps against the project frame grid (`frameDurationUs = 1_000_000.0 / projectFps`) using rational rounding to support `24`, `23.976`, `25`, `29.97`, `30`, `50`, `59.94`, and `60 fps`.

```kotlin
// Conceptual Pure-Kotlin Immutable Domain Structure (Specification)
data class TimelineSnapshot(
    val revision: Long,
    val fps: RationalFps,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val tracks: List<Track>,
    val markers: List<TimelineMarker>
)
```

### Track Types & Z-Order Compositing
- **Primary Video Track (`MAIN_VIDEO`):** Magnetic base layer (`zIndex = 0`) supporting ripple edits and inline transitions.
- **Overlay / PiP Tracks (`OVERLAY_VIDEO`):** Free-positioned video/photo layers composited above `MAIN_VIDEO`.
- **Text & Motion Graphic Tracks (`GRAPHIC_TEXT`):** Vector shapes, Lottie animations, kinetic typography, captions.
- **Adjustment Layers (`ADJUSTMENT`):** Virtual effect/color-grading spans applied across all tracks with lower `zIndex`.
- **Audio / Voiceover Tracks (`AUDIO`):** Dedicated PCM tracks with volume keyframes, pan, EQ, and ducking tags.

---

## 2. Timeline Editing Operations & Algorithms

| Operation | Behavior & Invariants |
| --- | --- |
| **Split (`splitAtPlayhead`)** | Divides a clip at `splitUs` into `leftClip` and `rightClip`; preserves continuity by interpolating keyframes at `splitUs` and pinning both sides of the curve. |
| **Trim (`trimHead` / `trimTail`)** | Clamps within `[0, assetDurationUs]`; in Ripple mode shifts downstream clips by `deltaUs`; in Non-Ripple mode adjusts adjacent gap/track freely. |
| **Ripple Delete** | Removes target clip(s) on `MAIN_VIDEO` and shifts all subsequent clips left by `clip.durationUs` (plus linked overlay/audio offsets if sync-lock is active). |
| **Slip Edit** | Shifts `sourceInUs` and `sourceOutUs` equally while keeping `timelineStartUs` and `timelineDurationUs` fixed. |
| **Slide Edit** | Moves a clip along the track while inversely trimming its preceding and succeeding neighbor clips without changing total timeline duration. |
| **Magnetic Snapping** | Snaps dragged clip edges & playhead within a zoom-adaptive `12.dp` pixel threshold to clip boundaries, project markers, and detected audio beat markers. |

---

## 3. Undo / Redo Command Architecture

Every timeline mutation runs through `TimelineCommandProcessor`:
- **Command Pattern (`execute()` / `undo()`):** Stores compact structural diffs (`TimelinePatch`) rather than cloning huge project trees on every drag event.
- **Gesture Coalescing:** Continuous slider/trim drags share a `transactionId` so dragging an exposure slider from `0.0` to `+1.4` collapses into **one clean Undo step** on pointer release (`ACTION_UP`).
- **History Depth:** Minimum **100 undo steps** held in memory, persisted across active sessions via the Room autosave journal.
