# Feature Specification: AI Background Removal & Matting

## 1. Feature Name
AI Background Removal & Subject Matting

## 2. Purpose
Separate human subjects or foreground objects cleanly from cluttered backgrounds without a physical green screen — enabling instant backdrop swaps, text-behind-subject effects, and studio blur portraits.

## 3. Complete Functionality
- **One-Tap Auto Cutout:** Instant subject/portrait segmentation generating an alpha matte per frame.
- **Dual Quality Modes:**
  - *Fast Real-Time Mode:* Smooth live preview during editing using GPU TFLite segmentation + temporal EMA smoothing.
  - *High-Precision Matting Mode:* Higher-resolution edge-refinement pass (guided filter / trimap matting) automatically selectable for final export or cached per clip.
- **Edge Tuning Controls:** Edge Feather, Matte Expand/Shrink (`-20..+20 px`), Temporal Flicker Smoothing slider, and Invert Cutout.
- **Creative Compositing:** Automatically supports placing text/graphics *behind* the cut-out subject on intermediate Z-tracks, replacing backdrop with solid colors, gradients, bokeh blur, images, or video layers.
- **Custom Brush Refine (Photo/Freeze Frame):** Quick paint-in/erase strokes for single frames or thumbnails.

## 4. User Interaction
- Select overlay or video clip -> tap `Cutout -> Remove Background` -> watch cutout apply live on the preview canvas.
- Fine-tune `Edge Feather` / `Expand` sliders or duplicate clip onto two tracks to sandwich animated text cleanly behind the person.

## 5. UI Requirements
- Toggleable checkerboard or neon-green Matte Overlay inspection mode to verify cutout edges easily.
- Clear status indicator when High-Precision Export Matting cache is active or processing.

## 6. Technical Implementation
- Powered by `:engine:ai` using **LiteRT / MediaPipe Selfie & Object Segmentation** running on the **TFLite GPU Delegate** (`GL_TEXTURE_2D` zero-copy texture output where supported) ([`ai-studio/ai-models-and-pipelines.md`](../ai-studio/ai-models-and-pipelines.md)).
- A lightweight GLSL **Joint Bilateral / Guided Edge Filter** + **Temporal Exponential Moving Average** blends previous frame alpha (`alpha[t-1]`) with current mask (`alpha[t]`) in `:engine:render` to eliminate binary mask edge shimmer on hair and shoulders.

## 7. Dependencies
- `:engine:ai` (LiteRT / MediaPipe segmentation model + GPU delegate)
- `:engine:render` (Guided edge smoothing & temporal alpha shader)

## 8. Performance Considerations
- Preview pipeline runs segmentation at model native tensor size (e.g., `256x256` / `384x384` / `512x512`) and upsamples smoothly via bilateral filter guided by the full-res RGB luma edge, sustaining `>= 24–30fps` live preview without overheating.
- On devices lacking GPU delegate support, caches foreground alpha masks into a lightweight temporal disk cache (`R8` frames) when toggled.

## 9. Testing Requirements
- **Unit Tests:** Temporal smoothing weight bounds, trimap threshold clamping, fallback behavior when GPU delegate initialization fails on older drivers.
- **Instrumented Tests:** Benchmark preview inference FPS on Adreno/Mali GPUs; verify zero GL texture leaks when toggling Background Removal on/off repeatedly.

## 10. Completion Criteria
- [ ] Runs 100% offline on-device without uploading user footage.
- [ ] Supports text-behind-subject layering and background replacement cleanly in 4K export.
- [ ] Temporal smoothing visibly suppresses edge flicker across moving subjects.
