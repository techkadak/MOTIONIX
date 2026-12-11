# Motion Graphics & Animation Engine

The `:engine:animation` module evaluates all time-varying parameters, spline trajectories, vector graphics, Lottie animations, particle emitters, and kinetic typography overlays in **MOTIONIX**.

## Documents in This Directory

| Document | Coverage |
| --- | --- |
| [**Animation & Vector Engine**](animation-and-vector-engine.md) | Keyframe interpolation math, Cubic Bezier & Spring evaluators, Lottie/SVG texture bridge, particle emitters, compound clips |

## Core Responsibilities

- Evaluates every animatable property cleanly in pure Kotlin/C++ math at any arbitrary `playheadUs`.
- Produces unified transform matrices (`4x4` model-view-projection matrices) and normalized shader parameter maps consumed identically by both preview and 4K export.
