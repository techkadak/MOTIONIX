# Feature Specification: Professional Color Grading & Scopes

## 1. Feature Name
Professional Color Grading & Live GPU Video Scopes

## 2. Purpose
Equip mobile filmmakers and advanced creators with precision color correction, creative tonal wheels, spline curves, selective HSL secondaries, and real-time broadcast scopes for accurate exposure and skin-tone grading.

## 3. Complete Functionality
- **Primary Correction:** Exposure (`EV`), Contrast, Highlights, Shadows, Whites, Blacks, Temperature, Tint, Saturation, Vibrance.
- **3-Way Color Wheels (Lift / Gamma / Gain):** Independent hue/chroma puck + luminance slider for Shadows (Lift), Midtones (Gamma), and Highlights (Gain).
- **Parametric Spline Curves:** Interactive multi-point Bezier curves for **Luma (Master)**, **Red**, **Green**, and **Blue** channels.
- **HSL Selective Grading:** Isolate 8 hue bands (Red, Orange, Yellow, Green, Cyan, Blue, Purple, Magenta) to adjust Hue shift, Saturation, and Luminance independently (plus eyedropper sampler on video frame).
- **Live Video Scopes:** Toggleable **Luma Waveform**, **RGB Parade**, **Vectorscope (with skin-tone I-line)**, and **Histogram** updated in real time while grading.
- **Compare & Copy Grade:** Hold-to-Compare original, Split-Screen Wipe, Reset Channel/All, and Copy/Paste Grade across clips.

## 4. User Interaction
- Open `Color` workspace -> switch cleanly between `Basic`, `Wheels`, `Curves`, `HSL`, `LUT`, and `Vignette` tabs.
- Tap Scope icon in top monitor overlay to dock/float live scopes in corner or split panel.
- Double-tap any slider thumb or color wheel center to reset that individual parameter to neutral `0`.

## 5. UI Requirements
- Custom Compose Canvas 3-way color wheels with smooth radial gradient, crosshairs, and fine-precision drag mode (`1/3x` sensitivity when holding drag steadily).
- Interactive Curves editor supporting add point (tap), drag point, delete point (long-press/flick off), and channel color indicators.
- High-legibility scope panel with adjustable opacity and scale (`0–100 IRE` markers).

## 6. Technical Implementation
- Unified multi-stage color shader executing in `RGBA16F` (fallback `RGBA8`) inside `:engine:effects` & `:engine:render` ([`color-grading/color-pipeline-and-scopes.md`](../color-grading/color-pipeline-and-scopes.md)).
- RGB/Luma curves bake on CPU into a `256x1 RGBA` 1D texture lookup whenever curve control points change (zero per-pixel spline evaluation in GLSL).
- Scopes compute asynchronously on a `256x144` downsampled frame copy via GLES 3.1 compute / scatter shader.

## 7. Dependencies
- `:engine:effects`
- `:engine:render`
- `:engine:animation` (supports keyframing Exposure, WB, Saturation, Wheels)
- `:core:ui` (Color Wheel, Spline Curve, Scope View widgets)

## 8. Performance Considerations
- Unified shader merges Primary + LGG + Curves + HSL into a single FBO pass (`< 1.2ms` at `1080p`), avoiding 5 separate FBO round-trips.
- Scopes run only when Scope overlay is visible, costing zero GPU cycles otherwise.

## 9. Testing Requirements
- **Unit Tests:** Curve monotonic spline interpolation LUT generation (`0..255`), neutral identity pass invariance, HSL wrap-around boundary math (`359° -> 0°`).
- **Instrumented Tests:** Verify identity grading preserves pixel values within `±1 LSB`; verify Vectorscope skin-tone alignment on calibrated SMPTE color bar test video.

## 10. Completion Criteria
- [ ] All Primary, Wheels, Curves, and HSL controls render identically in preview and 4K export.
- [ ] Live scopes update seamlessly during scrubbing and slider adjustments without dropping preview framerate.
