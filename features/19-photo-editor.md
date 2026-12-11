# Feature Specification: Integrated Non-Destructive Photo & Thumbnail Editor

## 1. Feature Name
Integrated Non-Destructive Photo & YouTube/Social Thumbnail Editor

## 2. Purpose
Give creators a complete companion still-image, cover art, and thumbnail studio sharing MOTIONIX's GPU color grading, `.cube` LUTs, AI background removal, masking, and kinetic typography without leaving the app.

## 3. Complete Functionality
- **Unified Canvas & Formats:** Import `JPEG`, `PNG` (including alpha), `WebP`, `HEIC`, and supported camera `DNG/RAW`; capture any video frame directly from the Studio Timeline as a new Photo project or Cover Image.
- **Aspect & Social Presets:** `16:9` (YouTube Thumbnail), `9:16` (Stories/Shorts Cover), `1:1`, `4:5`, `3:2`, or custom pixel dimensions (`up to 4K+`).
- **Non-Destructive Layer Stack:** Stacked Image layers, AI Subject Cutouts, Vector Shapes, Text overlays (with strokes, shadows, gradients), Stickers, and Adjustment Layers.
- **Shared Color, LUT & VFX Engine:** Full access to Primary grading, Lift/Gamma/Gain, RGB Curves, HSL, `.cube` 3D LUTs, Vignette, Film Grain, Glow, Blur, and Geometric/Bezier Masks.
- **Collage & Framing Tools:** Multi-photo grid layouts, borders, rounded frames, and drop shadows.
- **High-Res Export:** Export as `PNG` (with optional transparent background), `JPEG` (configurable quality `1..100`), or `WebP`, or set directly as a Video Project Cover Thumbnail.

## 4. User Interaction
- Launch `Photo Editor` from Dashboard OR tap `Edit Frame / Thumbnail` from Timeline Freeze Frame / Export Cover picker.
- Direct canvas pinch/drag/rotate gestures on every layer with alignment smart-guides; swipe layer panel to reorder z-index, toggle visibility, or adjust opacity/blend mode.

## 5. UI Requirements
- Clean floating Layer Stack drawer alongside the shared `:core:ui` Color/LUT/Text/Mask bottom dock.
- Toggleable Safe-Zone overlays (YouTube duration timestamp corner guard, Instagram grid margins).

## 6. Technical Implementation
- Reuses `:engine:render` and `:engine:effects` directly in **single-frame still mode** (`RenderFramePlan` at `t = 0`), avoiding duplicated filter or color-grading code!
- High-resolution export renders via tiled or full-resolution offscreen `FBO` (respecting `GL_MAX_TEXTURE_SIZE` / `GL_MAX_RENDERBUFFER_SIZE` hardware limits) and reads back cleanly into `Bitmap` / PNG / JPEG encoder via `PixelBuffer` / `ImageReader`.

## 7. Dependencies
- `:feature:photo`
- `:engine:render` & `:engine:effects`
- `:engine:animation` (SDF shapes & typography)
- `:engine:ai` (AI Background Removal for thumbnail cutouts!)

## 8. Performance Considerations
- Preview canvas scales large `12MP–50MP` source photos down to viewport-optimal proxy resolution (`<= 2048px`) during interactive slider dragging, then renders full target resolution (`<= min(imageSize, GL_MAX_TEXTURE_SIZE)`) on export.
- Downsampled memory caching prevents `OutOfMemoryError` when layering multiple 24MP photos.

## 9. Testing Requirements
- **Unit Tests:** Resolution clamping against `GL_MAX_TEXTURE_SIZE`, aspect crop coordinate math, PNG/JPEG export filename/MIME generation.
- **Instrumented Tests:** Export a multi-layer thumbnail (Cutout + Gradient Text + 3D LUT + Glow) and verify exact output dimensions and zero OOM on mid-range 4GB RAM devices.

## 10. Completion Criteria
- [ ] Shares 100% visual parity with MOTIONIX video color grading, LUTs, and typography.
- [ ] Exports transparent PNGs and crisp `1280x720` / `4K` thumbnails reliably offline.
