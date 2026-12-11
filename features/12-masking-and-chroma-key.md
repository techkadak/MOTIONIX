# Feature Specification: Masking (Geometric/Bezier) & Chroma Key

## 1. Feature Name
Masking (Linear, Radial, Geometric & Bezier Pen) and Chroma / Luma Key

## 2. Purpose
Enable precision compositing, split-screen effects, selective color/blur isolation, custom picture-in-picture cutouts, and clean green/blue-screen keying on Android.

## 3. Complete Functionality
- **Geometric Masks:** Linear (Split), Mirror (Dual parallel), Radial (Circle/Ellipse), Rectangle (with independent corner radius), Heart, Star.
- **Custom Bezier Pen Mask:** Tap to place control vertices on preview, adjust smooth/sharp corner tangents, close path, add/delete vertices, and **keyframe mask shape/position/scale/rotation/feather over time**.
- **Mask Controls:** Feather (`0–100%`), Mask Expansion/Contract (`-100..+100 px`), Invert Mask toggle, and Mask Mode (`Alpha Cutout` vs `Effect-Only Isolation` for Adjustment Layers/VFX).
- **Chroma Key:** Eyedropper color picker directly on preview frame (or preset Green/Blue), Tolerance/Similarity, Edge Feather/Smoothness, Shadow preservation, and **Spill Suppression** (desaturating/neutralizing reflected green/blue fringe on hair and shoulders).
- **Luma Key:** Key out pure darks or bright highlights cleanly (ideal for black-background stock overlays like sparks, lens flares, and ink splatters).

## 4. User Interaction
- Select clip -> tap `Mask` -> choose shape -> drag two-finger pinch/rotate directly on the preview mask overlay, or drag the feather arrow handle outward to soften edges visually.
- Select `Cutout -> Chroma Key` -> drag eyedropper loupe (magnified circular pixel zoom under finger!) over green/blue backdrop -> tune `Strength` and `Spill`.

## 5. UI Requirements
- Magnifier loupe rendered above finger offset during Chroma Key color sampling so thumb never obscures the sampled pixels.
- Crisp vector overlay handles on preview monitor (`Corner`, `Rotate`, `Feather` handles) auto-hidden during clean playback or export.

## 6. Technical Implementation
- **Geometric Masks:** Evaluated analytically via resolution-independent **SDF fragment shaders** in `:engine:effects` (zero jagged polygon edges even at 4K zoom).
- **Bezier Pen Masks:** Cubic Bezier segments flattened adaptively in screen/FBO space into signed-distance or stencil/alpha mask texture with smooth Gaussian feather pass.
- **Chroma Key Shader:** Operates in **YCbCr / Hue-Chroma cylindrical distance space** (`length(cbcr - keyCbCr)`) rather than naive RGB Euclidean distance, separating hue cleanly from shadow luma changes and applying luminance-preserving despill.

## 7. Dependencies
- `:engine:effects` (SDF mask, Bezier rasterizer, YCbCr Chroma Key + Despill shader)
- `:engine:render`
- `:engine:animation` (Mask path & transform keyframing)

## 8. Performance Considerations
- Geometric masks and Chroma Key compile into single-pass GLSL shaders (`< 0.6ms` at `1080p`).
- Bezier mask rasterization updates its mask texture only when vertices/keyframes change between frames.

## 9. Testing Requirements
- **Unit Tests:** Bezier path flattening tolerance, SDF feather boundary clamping (`[0..1]`), YCbCr conversion accuracy.
- **Instrumented Tests:** Golden-frame test verifying green-screen keying with subtle hair spill suppression and inverted feathered radial mask compositing.

## 10. Completion Criteria
- [ ] All geometric masks and Chroma/Luma keys animate via keyframes smoothly.
- [ ] Magnifier loupe eyedropper samples exact ungraded clip color cleanly.
- [ ] Zero green/blue halo artifacts when Spill Suppression is active on calibrated green-screen test clips.
