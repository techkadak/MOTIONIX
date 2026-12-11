# Feature Specification: Speed Ramping & Time Remapping

## 1. Feature Name
Speed Ramping & Variable Time Remapping

## 2. Purpose
Enable fluid cinematic slow-motion, hyper-smooth velocity edits, and expressive variable speed curves (e.g., fast-to-slow action ramps) with audio pitch preservation and frame-accurate timeline resizing.

## 3. Complete Functionality
- **Constant Speed Control:** Adjust uniform clip playback speed from `0.1x` (ultra slow-mo) up to `16x` (timelapse/hyperlapse).
- **Variable Speed Ramping (Curve Editor):** Interactive multi-node time-vs-speed curve (`0.1x .. 10x`) with smooth Bezier transitions between speed anchors plus built-in presets (*Montage, Hero Time, Bullet, Jump Cut, Flash In, Flash Out*).
- **Pitch Preservation Toggle:** Keep dialogue/music at natural vocal pitch across speed shifts (`0.25x .. 4.0x` via WSOLA), or disable for intentional chipmunk/slow-down SFX.
- **Frame Synthesis Integration:** Pair slow-motion segments (`< 1.0x`) with **Frame Duplication (Nearest)**, **Frame Blending**, or **Optical Flow** ([`17-optical-flow.md`](17-optical-flow.md)).
- **Dynamic Clip Duration Sync:** Changing speed curve automatically updates the clip's occupied duration on the timeline (and ripples downstream clips if on `MAIN_VIDEO`), updating beat alignment visually.

## 4. User Interaction
- Select clip -> tap `Speed` -> choose `Normal` (single slider) or `Curve` (presets + Custom Speed Graph).
- In `Curve` mode, scrub across the clip mini-timeline, tap `+ Add Beat/Point` at action peaks, and drag speed dots upward (`> 1.0x`) or downward (`< 1.0x`).

## 5. UI Requirements
- Interactive speed curve graph displaying `1.0x` horizontal baseline, vertical speed ruler (`0.1x` to `8.0x`), draggable spline nodes, and live calculated clip output duration (`00:08.4 -> 00:04.2`).

## 6. Technical Implementation
- **Exact Time Integral Mapping:** Instead of naive instantaneous `t * speed` (which causes backward jumps when speed drops!), `:engine:timeline` integrates the speed curve `f(u)` numerically (`sourceTime(timelineTime) = integral_0^t speed(u) du`) using piecewise cubic/trapezoidal lookup tables (`256` samples cached per clip revision).
- Guarantees **strict monotonicity** (`sourceTime` always moves smoothly forward even as speed slopes down) and exact inverse calculation for computing resulting timeline clip duration!
- Audio track passes instantaneous segment stretch factor directly to `:engine:audio` WSOLA time-stretcher ([`audio-engine/audio-dsp-and-mixer.md`](../audio-engine/audio-dsp-and-mixer.md)).

## 7. Dependencies
- `:engine:timeline` (monotonic integral time-remap solver)
- `:engine:media` (variable-rate frame decoding & high-speed frame skipping)
- `:engine:audio` (WSOLA pitch preservation)
- `:engine:ai` / `:engine:render` (Frame Blending / Optical Flow)

## 8. Performance Considerations
- Forward scrubbing at `> 4x` speed switches decoder strategy to keyframe/I-frame skip sampling during interactive preview so MediaCodec doesn't stall decoding 480 frames/second, while decoding full precision during export.
- Time integral LUT computes in `< 0.1ms` per curve edit.

## 9. Testing Requirements
- **Unit Tests:** Verify strict monotonicity of `sourceTime(t)` across arbitrary oscillating speed curves; verify inverse total timeline duration matches `integral` within `< 1ms`; verify `Keep Pitch` boundary clamping.
- **Instrumented Tests:** Export a `4x -> 0.25x -> 2x` speed-ramped clip and verify smooth velocity transitions and zero A/V drift at clip end.

## 10. Completion Criteria
- [ ] Speed curves never exhibit backward frame jumps during speed deceleration.
- [ ] Clip timeline width updates accurately and obeys Ripple/Undo semantics.
- [ ] Audio pitch preservation works smoothly without metallic clipping artifacts.
