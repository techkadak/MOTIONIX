# Feature Specification: Optical Flow Motion Interpolation

## 1. Feature Name
Optical Flow Motion Interpolation

## 2. Purpose
Transform standard `24fps`/`30fps` footage slowed down via Speed Ramping or Framerate Conversion into silky-smooth slow motion by synthesizing geometrically intermediate frames instead of choppy frame duplication.

## 3. Complete Functionality
- **Motion Interpolation Modes:**
  - *Nearest Frame (Fastest):* Zero interpolation (default during live scrub).
  - *Frame Blending (Light):* Linear temporal alpha crossfade between `Frame[n]` and `Frame[n+1]`.
  - *Optical Flow (Pro Smooth):* Computes dense bidirectional motion vectors between adjacent frames and warps/blends intermediate pixels at fractional timestamp `t in (0.0, 1.0)`.
- **Smart Scene-Cut Guard:** Automatically suppresses optical flow warping across abrupt scene cuts (detected by histogram/SAD threshold) to prevent grotesque morphing artifacts on hard cuts.
- **Background Pre-Analysis / Export-Time Execution:** Generates smooth interpolated frames reliably during final export (and optional cached preview range on capable hardware).

## 4. User Interaction
- Inside clip `Speed` panel, tap `Make it Smoother` -> select `Frame Blending` or `Optical Flow`.
- Preview indicator shows `"Optical Flow active on export (or cached preview)"` with optional `Pre-Render Preview Range` button for instant smooth playback verification on device.

## 5. UI Requirements
- Visual comparison badge (`Standard 30fps -> Optical Flow 60fps`).
- Explicit progress bar and cancel control when pre-caching optical flow frames, plus graceful low-memory warning on budget devices.

## 6. Technical Implementation
- Implemented in `:engine:ai` and `:engine:render` ([`ai-studio/ai-models-and-pipelines.md`](../ai-studio/ai-models-and-pipelines.md)):
  - **Vulkan / GLES Compute Path (Primary):** Coarse-to-fine multi-scale pyramid block-matching / Lucas-Kanade / DIS optical flow computing bidirectional flow fields `(flow_0->1, flow_1->0)` in half-res compute buffers, followed by occlusion-aware bidirectional warping shader in `:engine:render`.
  - **Fallback Path:** Automatically falls back cleanly to **Frame Blending** if Vulkan/GLES compute shaders fail device probe or available RAM drops below threshold.

## 7. Dependencies
- `:engine:ai` (Optical Flow estimator & occlusion heuristic)
- `:engine:render` (Bidirectional flow warp shader & compute dispatch)
- `:engine:media` (Adjacent `Frame[n]` & `Frame[n+1]` dual-buffer access)

## 8. Performance Considerations
- Flow computation runs on downsampled `540p`/`720p` luma pyramids and upsamples motion vectors bilinearly for `1080p`/`4K` pixel warping — cutting compute cost by `4x–9x` while keeping edges sharp.
- Only invoked for clips where effective speed `< 0.95x` or target export fps exceeds source fps.

## 9. Testing Requirements
- **Unit Tests:** Fractional phase `alpha` computation from speed curve integral, scene-cut threshold detection preventing cross-cut morphing.
- **Instrumented Tests:** Synthetic moving-circle & panning-grid test clips verifying midpoint `t = 0.5` synthesized frame places moving edges accurately at `0.5 * displacement` (measured via SSIM against ground truth).

## 10. Completion Criteria
- [ ] Produces visibly smoother slow-motion output than nearest-frame duplication without cross-cut ghosting.
- [ ] Degrades safely to Frame Blending on devices without compute support without crashing export.
