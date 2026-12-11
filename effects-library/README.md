# Effects Library & Shader Engine

The `:engine:effects` module defines the node-based VFX catalog, cinematic filters, GLSL/SPIR-V shaders, parameter metadata schemas, and Adjustment Layer evaluation logic for **MOTIONIX**.

## Documents in This Directory

| Document | Coverage |
| --- | --- |
| [**Shader & VFX Catalog**](shader-and-vfx-catalog.md) | Complete VFX & cinematic filter taxonomy, GLSL uniform interface, multi-pass optimization, and dynamic UI schema |

## Core Design Principles

- **Metadata-Driven Inspector UI:** Each shader declares its parameter schema (`id`, `label`, `min`, `max`, `default`, `keyframable`, `unit`) so Compose inspector sliders and keyframe diamonds generate automatically without per-effect UI boilerplate.
- **Deterministic Randomness:** Effects like Film Grain, VHS Noise, and Glitch seed their PRNG directly from `frameTimeUs` so re-renders and exports remain reproducible.
