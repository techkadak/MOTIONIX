# Transition Engine Specification

## 1. Timeline Overlap & Duration Handling

When a creator places a transition of duration `D` (default `500ms`, adjustable `100ms..3000ms`) between `Clip A` (outgoing) and `Clip B` (incoming):
- **Head/Tail Handle Mode (Non-Timeline-Shortening when handles exist):** Uses post-out handle frames of `Clip A` and pre-in handle frames of `Clip B` across `[cutPoint - D/2, cutPoint + D/2]`.
- **Freeze-Edge / Overlap Fallback:** If either clip sits at absolute media boundary (`sourceIn == 0` or `sourceOut == assetDuration`), MOTIONIX either overlaps clips cleanly or freezes/extends boundary frames gracefully while warning the user with a subtle amber handle indicator.

---

## 2. Dual-Input GLSL Shader Contract

```glsl
#version 300 es
precision highp float;

in vec2 vTexCoord;
out vec4 fragColor;

uniform sampler2D uFromTex;   // Outgoing Clip A rendered FBO
uniform sampler2D uToTex;     // Incoming Clip B rendered FBO
uniform float uProgress;      // Eased transition progress [0.0 .. 1.0]
uniform vec2 uResolution;
uniform vec2 uDirection;      // Optional directional vector (wipes/whip pans)
```

During `[transitionStartUs, transitionEndUs]`, `:engine:media` maintains active decoders for **both** `Clip A` and `Clip B`, rendering each to its own clip FBO before invoking the transition pass.

---

## 3. Built-In Transition Catalog

| Category | Transitions | Key Characteristics |
| --- | --- | --- |
| **Basic & Dissolve** | Cross Dissolve, Dip to Black, Dip to White, Additive Flash | Linear or S-curve opacity/luma ramp |
| **Directional & Whip** | Whip Pan (Left/Right/Up/Down), Slide Push, Split Barn Door, Motion Wipe | Velocity-matched directional blur along `uDirection` |
| **Zoom & Spin** | Zoom In/Out Blur, Spin Swirl Blur, Optical Lens Pull | Radial/rotational UV sampling with chromatic edge split |
| **Creative & VFX** | Glitch Slice Cut, Light Leak Burn, Ink Matte Reveal, Pixelate Dissolve, 3D Page Flip / Cube | Procedural noise/burn/3D perspective projection |
| **Audio Crossfade** | Equal-Power (`cos`/`sin` -3dB center), Linear Fade, Fast Cut | Automatically paired (with manual override toggle) to prevent volume dips |
