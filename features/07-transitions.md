# Feature Specification: Video & Audio Transitions

## 1. Feature Name
Video & Audio Transitions

## 2. Purpose
Enable seamless, stylized scene changes between adjacent video, photo, and graphic clips with dual-input GPU shaders and automatically paired audio crossfades.

## 3. Complete Functionality
- **Visual Transition Catalog:**
  - *Dissolves & Fades:* Cross Dissolve, Dip to Black, Dip to White, Additive Light Flash.
  - *Motion & Camera:* Whip Pan (4 directions), Push Slide, Zoom In/Out Blur, Spin Swirl.
  - *Geometric & Wipes:* Linear Wipe, Iris Circle, Barn Door, Diagonal Split.
  - *VFX & Stylized:* Glitch Cut, Light Leak Burn, Ink Matte, Pixelate, 3D Cube / Flip.
- **Configurable Duration & Easing:** Adjustable duration (`0.1s` to `3.0s` clamped to available handle/clip length), easing curve selection, and directional vectors.
- **Paired Audio Crossfade:** Equal-power (`-3dB` center) or linear crossfade automatically applied to clip audio across the transition span (with toggle to keep hard audio cut / L-cut / J-cut).
- **Apply to All Cuts:** One-tap option to apply chosen transition across all cuts on the selected track.

## 4. User Interaction
- Tap the white/accent transition square badge situated at every cut point between clips on the timeline.
- Browse transitions by category with live looping miniature A/B preview -> tap to apply -> drag duration slider (`0.5s` default).

## 5. UI Requirements
- Clear bowtie/bridge icon on timeline showing exact transition overlap width visually at current zoom level.
- Warning badge if adjacent clips lack pre/post media handles (explaining overlap/edge-clamp adjustment).

## 6. Technical Implementation
- Handled by `:engine:timeline` transition span metadata and `:engine:effects` dual-texture GLSL shaders (`uFromTex`, `uToTex`, `uProgress`) ([`transitions/transition-engine-spec.md`](../transitions/transition-engine-spec.md)).
- `:engine:media` pre-warms decoder for incoming `Clip B` `>= 1.5s` ahead of `transitionStartUs` so transition start never drops a frame.
- `:engine:audio` evaluates equal-power crossfade `cos(p * PI/2)` / `sin(p * PI/2)` in real time on `AudioThread`.

## 7. Dependencies
- `:engine:timeline`
- `:engine:media` (dual active decoder lookahead)
- `:engine:effects` & `:engine:render`
- `:engine:audio`

## 8. Performance Considerations
- Both `Clip A` and `Clip B` decode simultaneously only during `[transitionStartUs, transitionEndUs]` (`<= 3s` typically), preventing sustained multi-decoder pressure.
- Complex 3D/Blur transitions execute directional blur passes at adaptive resolution during live scrub, full-res on export.

## 9. Testing Requirements
- **Unit Tests:** Transition duration clamping against short clips (`clipDuration < requestedTransition`), equal-power gain sum verification (`gainA^2 + gainB^2 == 1.0`).
- **Instrumented Tests:** Dual-decoder transition playback test across consecutive 1-second clips verifying zero black flash frames at transition entry/exit.

## 10. Completion Criteria
- [ ] All transitions render smoothly at `uProgress = 0.0 -> 1.0` without frame stutter or seam flashes.
- [ ] Paired audio crossfades eliminate clicks/pops across cut points.
