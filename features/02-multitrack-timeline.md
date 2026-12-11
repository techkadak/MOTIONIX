# Feature Specification: Professional Multitrack Timeline

## 1. Feature Name
Professional Multitrack Timeline

## 2. Purpose
Deliver a responsive, multi-layered, frame-accurate nonlinear editing (NLE) workspace supporting unlimited stacked video overlays, text/motion graphics, adjustment layers, and synchronized audio tracks at 60fps UI fluidity.

## 3. Complete Functionality
- **Multi-Layer Track Stack:** Supports Primary Magnetic Video (`V1`), unlimited Video Overlays / Picture-in-Picture (`V2..Vn`), Graphic/Text/Caption tracks (`T1..Tn`), Adjustment Layers (`ADJ`), and Audio/Voiceover tracks (`A1..An`).
- **Track Controls:** Per-track Visibility toggle (Eye), Audio Mute (`M`), Solo (`S`), Track Lock (prevents accidental edits), Track Collapse/Expand height, and Track Reordering.
- **Zoom & Navigation:** Continuous horizontal pinch-to-zoom from whole-project overview (`10 px/sec`) down to individual frame grid ticks (`1200 px/sec`), plus Timeline Minimap / Quick-Jump Markers.
- **Thumbnail & Waveform Strips:** Dynamic adaptive filmstrip thumbnails and multi-resolution audio waveform peaks drawn across visible clip bounds.
- **Magnetic Snapping & Markers:** Toggleable magnetic snapping between clip edges, playhead, beat markers, and user timeline markers; color-coded custom timeline markers with notes.
- **Multi-Select & Grouping:** Multi-clip lasso/tap selection for batch move, delete, copy-paste attributes, or **Create Compound Clip**.

## 4. User Interaction
- Horizontal drag scrolls timeline smoothly under a fixed center playhead (with inertial fling settling to nearest frame boundary).
- Two-finger horizontal pinch zooms timeline centered on the playhead; vertical scroll pans across stacked tracks.
- Long-press clip enables drag-to-reorder across tracks or reposition in time with translucent ghost preview and snap highlight lines.

## 5. UI Requirements
- Custom Compose `Canvas` / `Layout` rendering virtualized visible clips only (never instantiating Compose nodes for offscreen clips).
- Color-coded track headers pinned on the left edge with quick mute/hide/lock toggles.
- Distinct visual indicators for Missing Media, Applied Keyframes (mini diamonds on clip), Transitions (bowtie bridges), and Linked Audio.

## 6. Technical Implementation
- Timeline layout calculates visible `[viewportStartUs, viewportEndUs]` window and queries spatial index intervals from `TimelineSnapshot` ([`video-engine/timeline-data-model.md`](../video-engine/timeline-data-model.md)).
- Video filmstrip sprite thumbnails are extracted asynchronously by `:engine:media` and stored in LRU memory + disk cache; waveform draws precomputed `.peak` mipmaps from `:engine:audio` ([`audio-engine/audio-dsp-and-mixer.md`](../audio-engine/audio-dsp-and-mixer.md)).
- Snap candidate index updates incrementally per gesture start for `O(log N)` lookup per drag frame.

## 7. Dependencies
- `:engine:timeline`
- `:engine:media` (thumbnail extractor)
- `:engine:audio` (waveform peak mipmap reader)
- `:core:ui` (custom Compose timeline canvas & gesture detectors)

## 8. Performance Considerations
- Must hold `< 16.6ms` UI frame time (60fps) and `< 8.3ms` on 120Hz displays even with 10 tracks and 100+ clips.
- Thumbnail decoding throttles strictly when scrolling velocity exceeds threshold (`flingState`), prioritizing visible stationary frames.
- Zero per-frame Kotlin `List` allocations inside `DrawScope.onDraw`.

## 9. Testing Requirements
- **Unit Tests:** Spatial overlap checks, magnetic snap tolerance math across zoom levels, track z-index ordering invariants.
- **Macrobenchmark:** Scroll and pinch-zoom stress benchmark with 12 tracks / 80 clips verifying `< 5%` janky frames.

## 10. Completion Criteria
- [ ] Smooth pinch-to-zoom from multi-minute overview to single-frame grid.
- [ ] Track mute/hide/lock/solo states reflect immediately in preview and export.
- [ ] Filmstrips and waveforms load progressively without blocking scrub gestures.
