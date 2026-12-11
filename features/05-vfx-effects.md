# Feature Specification: VFX Effects Suite

## 1. Feature Name
VFX Effects Suite (Blur, Glow, Distortion, Glitch, VHS, Lens Flare, Shake, Time Echo & Adjustment Layers)

## 2. Purpose
Provide real-time GPU-accelerated visual effects and stackable Adjustment Layers so creators can craft music videos, gaming edits, vlogs, and cinematic sequences entirely on Android.

## 3. Complete Functionality
- **Stackable Non-Destructive Effect Pipeline:** Apply multiple VFX nodes per clip or per Adjustment Layer, reorder stack order, toggle individual effects on/off, and blend master intensity (`0–100%`).
- **Effect Categories:**
  - *Blur & Focus:* Gaussian, Dual-Kawase Blur, Directional Motion Blur, Radial Zoom Blur, Tilt-Shift.
  - *Light & Glow:* Bloom/Glow, Halation, Anamorphic Lens Streak, Light Leaks, God Rays.
  - *Distortion & Lens:* Chromatic Aberration, Barrel/Fisheye Lens Warp, Wave/Ripple, Shockwave, Swirl.
  - *Glitch & Retro:* RGB Split, Digital Slice Glitch, VHS Tracking/Scanlines, CRT Phosphor, Film Gate Weave.
  - *Camera & Time:* Handheld Shake (amplitude/frequency/motion blur), Frame Echo/Ghost Trail, Strobe.
- **Adjustment Layers:** Full-track or trimmed overlay layers applying their VFX stack onto all underlying tracks simultaneously.
- **Keyframable Parameters:** Every effect slider supports keyframe animation over clip/layer duration.

## 4. User Interaction
- Select clip (or tap `Add Adjustment Layer`) -> open `VFX` sheet -> preview live effect thumbnails rendered against the current playhead frame.
- Tap effect to add to stack -> adjust metadata-driven sliders -> tap diamond icon to keyframe peaks (e.g., beat-synced Shockwave or Shake).

## 5. UI Requirements
- Live mini-preview effect tiles generated from current playhead frame.
- Reorderable VFX Stack list with eye toggle, intensity quick slider, mask-effect scope toggle, and delete icon.
- Auto-generated slider controls driven by shader parameter metadata (`effects-library/shader-and-vfx-catalog.md`).

## 6. Technical Implementation
- Compiled `#version 300 es` GLSL shaders managed by `ShaderRegistry` inside `:engine:effects` ([`effects-library/shader-and-vfx-catalog.md`](../effects-library/shader-and-vfx-catalog.md)).
- Multi-pass heavy shaders (Kawase Blur, Bloom) run on downsampled half/quarter-res pooled FBOs inside `:engine:render`.
- All time-varying noise shaders derive randomness deterministically from `uTimeSec`.

## 7. Dependencies
- `:engine:effects`
- `:engine:render` (FBO ping-pong pool & shader cache)
- `:engine:animation` (keyframed uniform values)

## 8. Performance Considerations
- Shader programs pre-compile asynchronously at studio warmup to prevent mid-scrub UI stutter.
- Preview downscaling and Kawase pyramid blur ensure `>= 30/60fps` even with stacked Glow + Chromatic Aberration + Shake.
- Frame Echo ring buffer strictly caps history textures (`<= 4 frames`) and releases immediately when effect disables.

## 9. Testing Requirements
- **Unit Tests:** Effect stack serialization, parameter clamping, metadata schema validation.
- **Instrumented Tests:** Compile and execute every bundled GLSL shader across Adreno and Mali devices; verify zero GL errors (`glGetError() == GL_NO_ERROR`) and SSIM golden-frame checks.

## 10. Completion Criteria
- [ ] All VFX categories compile cleanly with zero driver warnings on ES 3.0+.
- [ ] Adjustment layers composite accurately over multi-track clips.
- [ ] Exported video matches live preview timing and intensity identically.
