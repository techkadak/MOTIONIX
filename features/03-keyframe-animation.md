# Feature Specification: Keyframe Animation & Interpolation Curves

## 1. Feature Name
Keyframe Animation & Interpolation Curves

## 2. Purpose
Enable creators to animate virtually any spatial, visual, mask, or audio property smoothly over time with desktop-grade easing curves and custom Bezier graph control.

## 3. Complete Functionality
- **Animatable Properties:** Position `(X, Y)`, Scale `(X, Y)`, Rotation, Anchor Point, Opacity, Color Adjustments, Effect Uniforms (`Blur Radius`, `Glow Intensity`, `Glitch Amount`), Mask Vertices/Feather/Expansion, Audio Volume & Pan.
- **Keyframe Operations:** Add/Remove keyframe at playhead, Next/Previous Keyframe jump buttons, Drag keyframe along clip timeline, Copy/Paste keyframe values, Clear all keyframes for a property.
- **Interpolation & Graph Editor:** `Linear`, `Hold/Step`, `Ease In`, `Ease Out`, `Ease In-Out`, `Spring`, and **Custom Cubic Bezier `(x1, y1, x2, y2)`** with interactive two-handle curve graph editor and preset library.
- **Auto-Keyframe Mode:** Optional toggle where adjusting a property automatically inserts/updates a keyframe at the current playhead once at least one keyframe exists on that property.

## 4. User Interaction
- Tap the Keyframe Diamond button next to any transform or effect slider to toggle keyframing.
- Diamond icon highlights Cyan (`#22D3EE`) when playhead sits directly on a keyframe, outlined when between keyframes.
- Selecting the curve segment between two keyframes opens the bottom-sheet **Curve Graph Editor** to pick presets or drag Cubic Bezier tangent handles directly.

## 5. UI Requirements
- Keyframe diamonds plotted cleanly along a compact sub-row inside selected clips on the timeline.
- Dedicated `Previous Keyframe` / `Add-Remove` / `Next Keyframe` navigation cluster in the inspector header.
- Interactive Bezier Graph Canvas showing normalized `[0..1]` time-vs-value curve, tangent control handles, and overshoot bounds visualization.

## 6. Technical Implementation
- Pure Kotlin evaluation inside `:engine:animation` ([`motion-graphics/animation-and-vector-engine.md`](../motion-graphics/animation-and-vector-engine.md)) solving cubic Bezier equations via Newton-Raphson with binary-search fallback for monotonicity.
- Splitting a clip automatically evaluates interpolated property values at `splitUs` and locks synthetic boundary keyframes on both resulting segments so animation velocity remains identical.
- Evaluated per-frame values populate `RenderFramePlan` and `AudioMixPlan`.

## 7. Dependencies
- `:engine:animation`
- `:engine:timeline` (split keyframe continuity & command history)
- `:core:ui` (Bezier Curve Graph Canvas component)

## 8. Performance Considerations
- Binary search over sorted `Keyframe` array (`O(log K)`) per active property — negligible CPU cost (`< 0.1ms` per frame for 50 active properties).
- Zero object allocations during playback evaluation loop via primitive/reusable float buffers.

## 9. Testing Requirements
- **Unit Tests:** Verify exact mathematical boundary values at `t0`, `t1`, midpoint easing outputs, `Hold` step transitions, `Split` velocity preservation, and extreme steep Bezier slope stability (no `NaN` / divide-by-zero).
- **UI Tests:** Verify Bezier handle dragging updates preview state and coalesces into a single Undo entry.

## 10. Completion Criteria
- [ ] All transform, effect, mask, and audio gain properties support keyframing.
- [ ] Custom Cubic Bezier curves export identically to real-time preview.
- [ ] Splitting or trimming keyframed clips preserves smooth motion continuity.
