# Feature Specification: Core Video Editing Capabilities

## 1. Feature Name
Core Video Editing Capabilities (Trim, Split, Crop, Transform, Reverse, Freeze Frame, Aspect Ratios)

## 2. Purpose
Provide fast, frame-accurate, non-destructive foundational video clip manipulation tools enabling creators to assemble, cut, reframe, and arrange raw camera footage on Android without degrading original media files.

## 3. Complete Functionality
- **Trim & Cut:** Head trim, tail trim, trim-left-of-playhead, trim-right-of-playhead, and split-at-playhead (`splitAtPlayhead`).
- **Delete Modes:** Standard delete (leaves gap on overlays or closes gap via optional magnetic mode) and Ripple Delete (closes gap and shifts downstream clips cleanly).
- **Slip & Slide Edits:** Slip source window within clip bounds without moving timeline timestamps; Slide clip between neighboring trims.
- **2D Spatial Transform:** Position `(X, Y)`, Scale `(X, Y)` (locked or independent aspect), Rotation (`-360°` to `+360°`), Anchor point offset, Horizontal/Vertical Flip, `90°` quick rotate.
- **Non-Destructive Crop & Aspect Fit:** Freeform crop, preset aspect crops (`16:9`, `9:16`, `1:1`, `4:5`, `21:9`, `4:3`), and canvas framing (`Fit`, `Fill`, `Blurred Background Fill`, `Solid/Gradient Backdrop`).
- **Reverse & Freeze Frame:** Reverse clip playback (backed by short-GOP proxy pre-decode for fluidity) and extract current frame at playhead as an independent still-image clip (`default 3.0s`, user-resizable).
- **Clip Operations:** Duplicate, Replace Clip (preserving existing effects/keyframes/transforms), Detach Audio to separate audio track, and Opacity/Blend Modes.

## 4. User Interaction
- Tap clip on timeline to select; contextual bottom action bar switches to clip operations (`Split`, `Speed`, `Crop`, `Transform`, `Reverse`, `Freeze`, `Replace`, `Delete`).
- Drag left/right yellow/cyan trim handles directly on the timeline; haptic tick fires when snapping to adjacent clip boundaries or playhead.
- Direct manipulation on the preview monitor: single-finger drag moves clip with center/rule-of-thirds snap guides; pinch scales; two-finger twist rotates with `0°/90°/180°` magnetic detents.

## 5. UI Requirements
- Visual handle highlights (`>= 48dp` touch target) with floating live trim-delta tooltip (`+00:01.12`).
- Canvas Aspect Ratio selector modal with instant live preview framing and safe-zone overlays (Reels/Shorts/TikTok UI safe margins).
- Crop viewport overlay showing grid lines, draggable corners, and angle reset chip.

## 6. Technical Implementation
- Implemented cleanly as immutable `EditorCommand` transformations inside `:engine:timeline` ([`video-engine/timeline-data-model.md`](../video-engine/timeline-data-model.md)).
- Crop and 2D Transform compile directly into normalized UV crop rects and `4x4` MVP matrices inside `:engine:render` ([`rendering-engine/opengl-vulkan-pipeline.md`](../rendering-engine/opengl-vulkan-pipeline.md)) — zero CPU bitmap cropping.
- Reverse clips schedule background intra-frame proxy generation via `:engine:media` ([`video-engine/media3-mediacodec-ffmpeg.md`](../video-engine/media3-mediacodec-ffmpeg.md)).

## 7. Dependencies
- `:engine:timeline` (immutable graph, command processor, undo/redo)
- `:engine:media` (MediaCodec decoder pool, reverse proxy generator)
- `:engine:render` (UV crop + MVP transform + background blur fill)
- `:core:model` (`Clip`, `Transform2D`, `CropRect`, `AspectRatio`)

## 8. Performance Considerations
- Every trim/split command completes in `< 2ms` on background/default worker thread.
- Direct monitor drag gestures update a transient preview override state at VSync `60/120Hz` and commit one coalesced Undo command on pointer release.
- Reverse proxy generation runs throttled via `WorkManager` / background thread without starving active preview decoders.

## 9. Testing Requirements
- **Unit Tests:** Verify `splitAtPlayhead` preserves exact total duration and splits keyframes smoothly; verify Ripple Delete shifts downstream clips & linked audio consistently; verify crop clamping `[0f..1f]`.
- **Instrumented Tests:** Golden-frame test verifying `90°` rotation, horizontal flip, and `16:9 -> 9:16` Blurred Background Fill render deterministically across Adreno/Mali GPUs.

## 10. Completion Criteria
- [ ] All core clip operations execute non-destructively with full Undo/Redo support.
- [ ] Reverse playback runs smoothly at preview framerate once short-GOP cache finishes.
- [ ] Zero timeline gap/overlap corruption across randomized fuzz sequences of trim/split/ripple commands.
