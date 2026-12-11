# Animation & Vector Graphics Engine Specification

## 1. Keyframe Evaluation & Interpolation Math

Every animatable property (`posX`, `posY`, `scaleX`, `scaleY`, `rotationDeg`, `anchorX`, `anchorY`, `opacity`, `effectParam[k]`, `maskPoints`, `audioGain`, `audioPan`) stores sorted `Keyframe(timeUs, value, easing)` records.

### Supported Interpolation Modes
1. **Hold / Step:** Holds `k[i].value` until `t >= k[i+1].timeUs` (ideal for instant cuts or beat flashes).
2. **Linear:** `lerp(v0, v1, u)` where `u = (t - t0) / (t1 - t0)`.
3. **Cubic Bezier (`(x1, y1, x2, y2)`):** Solved via Newton-Raphson (5 iterations + bisection fallback) for `u(x)` mapped to `y(u)`, matching industry-standard graph editor curves (`Ease In`, `Ease Out`, `Ease In-Out`, `Overshoot`).
4. **Spring Physics:** Critically damped / underdamped analytical harmonic oscillator for bouncy pop-ins and callouts.
5. **Spatial Motion Paths (2D Catmull-Rom / Bezier Splines):** Supports curved spatial movement trajectories with optional **Auto-Orient Along Path** rotation calculation.

---

## 2. Vector Graphics, Lower Thirds & Lottie Integration

| Graphic Type | Rasterization Pipeline | Caching Strategy |
| --- | --- | --- |
| **Parametric Shapes** (Rect, Rounded Rect, Circle, Polygon, Star, Arrow, Callout Line) | Signed Distance Field (SDF) GLSL shader OR high-DPI Skia Canvas upload | SDF evaluated resolution-independently in GPU shader (zero pixelation at any zoom!) |
| **SVG Vector Icons & Badges** | Android SVG/Vector parser -> rasterized onto GPU `Texture2D` at target screen/export DPI | Re-rasterized only when scale exceeds 1.5x cached mip threshold |
| **Lottie JSON Templates** | Lottie Android offscreen `LottieDrawable` rendered to `HardwareBuffer`/FBO at exact timeline `progress = localTimeUs / durationUs` | Frame-indexed deterministic seek (independent of system animation scale!) |
| **Lower Thirds & HUD Overlays** | Composed `CompoundGraphic` combining animated SDF backing shapes + kinetic text animators + icon slots | Evaluated recursively inside `:engine:animation` |

---

## 3. Procedural Particle Emitters

Lightweight GPU/CPU-instanced particle overlays (snow, embers, confetti, bokeh dust, sparks, rain):
- Deterministic seed (`clipId.hashCode() + frameIndex`) ensures **scrubbing backward/forward and exporting produce identical particle positions** (never uses non-deterministic `System.nanoTime()` or unseeded `Random()`).

---

## 4. Compound Clips & Nested Timelines

Creators can select multiple video, graphic, and text layers and invoke **Create Compound Clip**:
- Wraps selected tracks into a reusable sub-timeline rendered recursively into an intermediate FBO before applying outer transforms, masks, or transitions.
- Prevents cyclic nesting via DAG validation (`maxNestingDepth = 4` safeguard for mobile VRAM).
