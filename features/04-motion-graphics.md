# Feature Specification: Motion Graphics Engine

## 1. Feature Name
Motion Graphics Engine (Vector Shapes, Lottie, Lower Thirds, Callouts, Particle Emitters & Compound Clips)

## 2. Purpose
Empower creators to build broadcast-quality animated graphics, explainer callouts, HUDs, lower thirds, and stylized particle overlays natively inside MOTIONIX without round-tripping to desktop software.

## 3. Complete Functionality
- **Parametric Vector Shapes:** Rectangle, Rounded Rectangle, Circle/Ellipse, Triangle, Polygon, Star, Line, and Arrow with animated Fill (solid/linear/radial gradient), Stroke width/dash/cap, Corner radius, and Drop Shadow.
- **Lottie & SVG Support:** Import and play standard Lottie `.json` animations and `.svg` vectors synchronized strictly to timeline playhead progress (including speed multiplier and loop/ping-pong modes).
- **Pre-Built Animated Lower Thirds & Callouts:** Editable multi-element motion templates (title + subtitle + accent bar + badge) with exposed text, color, and duration overrides.
- **Procedural Particle Overlays:** Snow, Embers, Confetti, Bokeh Dust, Sparks, Rain with configurable density, speed, wind direction, size, and glow blend.
- **Compound Clips:** Group multiple video/shape/text layers into a single nestable composite container for shared masks, transitions, or global motion transforms.

## 4. User Interaction
- Tap `Graphics / Stickers` in bottom dock -> choose `Shapes`, `Lower Thirds`, `Callouts`, `Lottie`, or `Import SVG/JSON`.
- Drag corner handles on preview canvas to resize shapes proportionally or edit stroke/fill/corner radius via inspector tabs.
- Long-press multi-selected layers -> tap `Compound Clip` (and `Expand Compound Clip` to edit internals).

## 5. UI Requirements
- Clean category browser with animated vector thumbnails.
- Property inspector separating `Content / Style` (fill, stroke, text fields) from `Animation` (in/out/loop presets and keyframes).
- Recursive breadcrumb bar when stepping inside a Compound Clip (`Main Timeline > Compound 1`).

## 6. Technical Implementation
- Parametric shapes render via resolution-independent **Signed Distance Field (SDF)** fragment shaders inside `:engine:render` / `:engine:animation` ([`motion-graphics/animation-and-vector-engine.md`](../motion-graphics/animation-and-vector-engine.md)).
- Lottie frames rasterize deterministically on an offscreen hardware texture at normalized `progress` matching `playheadUs`, eliminating drift from Android's global animation duration scale.
- Particles seed PRNG deterministically from `(clipId, frameIndex)` for exact scrub/export reproducibility.

## 7. Dependencies
- `:engine:animation`
- `:engine:render` (SDF shader & FBO compositing)
- `lottie-android` (Apache-2.0)

## 8. Performance Considerations
- SDF vector shapes render in a single shader pass at full 4K sharpness with minimal texture memory.
- Lottie raster cache retains current + next frame texture only (`<= 2 textures` per active Lottie layer).
- Compound clips enforce `maxNestingDepth = 4` to guard mobile FBO memory ceilings.

## 9. Testing Requirements
- **Unit Tests:** Compound clip cycle detection, Lottie time-mapping & loop math, deterministic particle seeding across non-sequential seeks.
- **Instrumented Tests:** SSIM golden-frame tests verifying SDF anti-aliased strokes and gradients at `720p` and `4K`.

## 10. Completion Criteria
- [ ] Vector shapes remain razor-sharp at arbitrary scale/zoom during preview and 4K export.
- [ ] Lottie animations seek forward/backward cleanly with zero timing drift.
- [ ] Compound clips flatten and export reliably across multi-layer projects.
