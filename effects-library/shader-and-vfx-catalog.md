# Shader & VFX Catalog Specification

## 1. Standard GLSL Fragment Shader Contract

All MOTIONIX VFX shaders share a versioned `#version 300 es` interface compiled once at shader registry warm-up and cached per `EGLContext`:

```glsl
#version 300 es
precision highp float;

in vec2 vTexCoord;
out vec4 fragColor;

uniform sampler2D uInputTexture;
uniform vec2 uResolution;      // Active FBO width, height
uniform float uTimeSec;        // Timeline/clip local seconds (deterministic)
uniform float uIntensity;      // Global master mix [0.0 .. 1.0]
// Effect-specific uniforms (uParam0 .. uParam7)
```

---

## 2. VFX & Cinematic Filter Categories

| Category | Included Shaders / Effects | Pass Count & Optimization |
| --- | --- | --- |
| **Blur & Focus** | Dual-Kawase Blur, Gaussian Blur, Radial Zoom Blur, Directional Motion Blur, Tilt-Shift Bokeh | Downsampled 2x–4x pyramid FBO passes (Kawase runs 60fps in 4K!) |
| **Light & Glow** | Threshold Bloom/Glow, Film Halation (red/amber highlight bleed), Anamorphic Lens Streak, God Rays, Light Leaks | Half-res threshold + separable blur + additive composite |
| **Distortion & Lens** | Barrel/Pincushion Lens Warp, Chromatic Aberration (radial RGB split), Ripple/Wave, Swirl, Fisheye, Shockwave | Single-pass UV displacement |
| **Glitch & Retro** | RGB Shift Glitch, Digital Block Tear, VHS Tape Tracking & Scanlines, CRT Phosphor, Film Gate Weave | Single-pass deterministic hash using `uTimeSec` |
| **Camera Motion** | Handheld Camera Shake (Perlin noise X/Y/Roll), Speed Punch Zoom, Impact Flash | Evaluated in vertex/transform matrix + subtle motion blur |
| **Time & Echo** | Frame Echo / Ghost Trail, Strobe Freeze, Posterize Time | Ring buffer of `N` previous FBO snapshots (capped at 4 frames on mobile) |
| **Cinematic Filters** | Kodak/Fuji-inspired Film Stocks, Teal & Orange, Noir B&W, Bleach Bypass, Vintage 70s, Cyber Neon, Golden Hour | Single-pass parametric color matrix + optional procedural 35mm Film Grain + Vignette |

---

## 3. Adjustment Layers

An **Adjustment Layer** spans a configurable duration on an upper timeline track (`ADJUSTMENT`):
- When `:engine:render` composites tracks bottom-to-top (`zIndex = 0 .. N`), reaching an `AdjustmentLayer` runs its attached Color Grading, 3D LUT, and VFX nodes on the **combined FBO composite underneath it**, before upper text/UI layers render (or including them depending on track `zIndex`).
- Supports **Opacity**, **Blend Modes** (`Normal`, `Multiply`, `Screen`, `Overlay`, `Soft Light`, `Add`, `Color Dodge`), and **Spatial Masks** (selective grading/blur inside a shape!).
