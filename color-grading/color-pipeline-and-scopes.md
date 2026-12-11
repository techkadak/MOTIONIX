# Color Grading Pipeline, LUT Engine & GPU Scopes

## 1. Deterministic Color Processing Order

Color nodes evaluate in a strict, mathematically consistent order inside the GPU grading pass (`RGBA16F` where supported):

```mermaid
flowchart LR
    In["Decoded Frame\n(Rec.709 / HLG->Linear)"] --> Prim["1. Exposure & White Balance\n(Temp / Tint)"]
    Prim --> Tone["2. Highlights / Shadows\nWhites / Blacks & Contrast"]
    Tone --> LGG["3. 3-Way Wheels\n(Lift / Gamma / Gain)"]
    LGG --> Curves["4. Master & RGB\nSpline Curves (1D LUT)"]
    Curves --> HSL["5. Selective HSL\n(8 Hue Ranges)"]
    HSL --> LUT3D["6. Creative 3D LUT\n(.cube + Intensity Blend)"]
    LUT3D --> Fin["7. Vignette, Halation\n& Output Display Transform"]
```

---

## 2. Color Grading Controls

| Tool | Range & Behavior |
| --- | --- |
| **Exposure / Brightness** | `-4.0 EV` to `+4.0 EV` linear exposure scaling prior to tone curve |
| **White Balance** | Temperature (`-100..+100` Kelvin shift) & Tint (`-100..+100` Green-Magenta axis) |
| **Tonal Sliders** | Contrast, Highlights, Shadows, Whites, Blacks, Saturation, Vibrance (skin-tone-aware chroma boost) |
| **Lift / Gamma / Gain** | 3-way color wheels + luminance rings affecting darks, midtones (power curve), and highlights |
| **Spline Curves** | 256-entry 1D RGBA lookup texture generated from user Bezier points on **Luma**, **Red**, **Green**, **Blue** |
| **HSL Secondary** | Independent Hue, Saturation, Luminance shift across Red, Orange, Yellow, Green, Cyan, Blue, Purple, Magenta |

---

## 3. `.cube` 1D & 3D LUT Parser & GPU Sampling

- **Supported Formats:** Industry-standard Adobe `.cube` 3D LUTs (`LUT_3D_SIZE` `17`, `25`, `32`, `33`, `64`, `65`) and 1D `.cube` LUTs (`LUT_1D_SIZE`), honoring `DOMAIN_MIN` and `DOMAIN_MAX`.
- **Security & Validation:** Rejects files with `LUT_3D_SIZE > 65`, non-finite floats (`NaN`/`Inf`), or line counts exceeding strict memory ceilings.
- **GPU Execution:** Uploads parsed float triplets into `GL_TEXTURE_3D` (`GL_RGB16F` or `GL_RGB8`) with `GL_LINEAR` hardware trilinear filtering (plus optional tetrahedral interpolation shader toggle for high-precision skin tones) and intensity slider (`0%–100%`).

---

## 4. Real-Time GPU Video Scopes

Executed on a downsampled `256x144` copy of the graded frame via GLES 3.1 Compute / scatter vertex shaders at 30–60Hz without stalling playback:
- **Luma Waveform:** Spatial left-to-right IRE (`0–100`) brightness distribution.
- **RGB Parade:** Side-by-side Red, Green, Blue waveforms for instant white-balance and tint diagnosis.
- **Vectorscope:** Hue angle & saturation radius plot with **skin-tone indicator line (`I-line`)**.
- **Histogram:** Luma & per-channel clipping indicators (`0` crush / `255` blowout).
