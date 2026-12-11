# Contributing to MOTIONIX

Thank you for your interest in contributing to **MOTIONIX**! Whether you are refining technical specifications, writing Kotlin/Jetpack Compose UI, optimizing GLSL/Vulkan shaders, improving audio DSP, or writing instrumented frame-accuracy tests, this guide establishes the standards that keep the codebase reliable, performant, and maintainable.

---

## Table of Contents

1. [Code of Conduct](#code-of-conduct)
2. [Current Project Phase](#current-project-phase)
3. [Ways to Contribute](#ways-to-contribute)
4. [Branching & Commit Conventions](#branching--commit-conventions)
5. [Engineering & Architecture Standards](#engineering--architecture-standards)
6. [Documentation & Feature Spec Standards](#documentation--feature-spec-standards)
7. [Pull Request Workflow & Checklist](#pull-request-workflow--checklist)
8. [Licensing & Attribution](#licensing--attribution)

---

## Code of Conduct

All contributors and maintainers agree to abide by our [Code of Conduct](CODE_OF_CONDUCT.md). Please treat fellow contributors with respect and keep discussions constructive and technical.

---

## Current Project Phase

MOTIONIX is currently in **Phase 0 (Repository, Architecture & Complete Specification Foundation)** prior to importing the Master Build Specification and starting Android code implementation.

- **Right now:** Contributions focus on documentation clarity, architectural review, issue triage, shader/pipeline specs, and test strategy improvements.
- **Never commit:** Secrets, `google-services.json`, API keys, keystores, proprietary third-party LUTs/fonts/models without compatible open licenses, or unapproved GPL-only code into Apache-2.0 modules.

---

## Ways to Contribute

- **Architecture & Documentation:** Improve specs in [`architecture/`](architecture/), [`features/`](features/), or subsystem docs.
- **Bug Reports:** File detailed device, SoC, codec, and reproduction steps using the [Bug Report Template](.github/ISSUE_TEMPLATE/bug_report.md).
- **Feature Proposals:** Suggest new VFX shaders, transitions, audio DSP nodes, or UX workflows using the [Feature Request Template](.github/ISSUE_TEMPLATE/feature_request.md).
- **Testing & Benchmarks:** Once code implementation starts, add JUnit unit tests, Compose UI tests, golden-frame shader comparison tests, and Macrobenchmark profiles.

---

## Branching & Commit Conventions

### Branch Naming
Create short-lived feature or documentation branches from `main`:
- `feat/<scope>-<short-description>` (e.g., `feat/timeline-ripple-delete`)
- `fix/<scope>-<short-description>` (e.g., `fix/render-egl-context-loss`)
- `docs/<scope>-<short-description>` (e.g., `docs/audio-ducking-spec`)
- `perf/<scope>-<short-description>` (e.g., `perf/export-4k-zerocopy`)
- `test/<scope>-<short-description>` (e.g., `test/color-cube-lut-parser`)

### Conventional Commits
Follow [Conventional Commits v1.0.0](https://www.conventionalcommits.org/):

```text
<type>(<optional-scope>): <imperative lowercase summary>

[optional body explaining WHY, architectural trade-offs, and benchmarks]

[optional footer: Refs #123 / BREAKING CHANGE: ...]
```

Allowed types: `feat`, `fix`, `docs`, `style`, `refactor`, `perf`, `test`, `build`, `ci`, `chore`.

---

## Engineering & Architecture Standards

When Android implementation begins, all code PRs must conform to the architecture defined in [`architecture/system-architecture.md`](architecture/system-architecture.md):

1. **Clean Architecture & Module Boundaries:**
   - `:feature:*` modules communicate through `:core:*` domain models and `:engine:*` interfaces — never bypass into another feature's internals.
   - Domain layers remain pure Kotlin (no `android.*` framework dependencies in domain use cases or timeline math).
2. **Thread Safety & Real-Time Guarantees:**
   - Never perform disk I/O, MediaCodec sync calls, or heavy bitmap allocations on the Compose UI / Main thread.
   - Respect dedicated render (`@RenderThread`) and audio (`@AudioThread`) thread ownership for `EGLContext`, GL textures, and Oboe/PCM buffers.
3. **Zero-Leak & Lifecycle Discipline:**
   - Release `MediaCodec`, `MediaExtractor`, `EGLSurface`, GL `Texture`/`FBO` IDs, and `HardwareBuffer` handles deterministically on error and cancellation paths.
4. **License Hygiene (Critical for Video/Audio Libraries):**
   - MOTIONIX core is licensed under **Apache License 2.0**.
   - Do **not** statically link GPL-licensed libraries (e.g., GPL builds of FFmpeg with `libx264`/`libx265`) into core modules. Follow the isolation rules documented in [`docs/licensing-and-compliance.md`](docs/licensing-and-compliance.md).

---

## Documentation & Feature Spec Standards

- Every feature document inside [`features/`](features/) **must** include all 10 numbered sections (`1. Feature Name` through `10. Completion Criteria`).
- Use clear Markdown tables, Mermaid diagrams (GitHub-compatible `flowchart`, `sequenceDiagram`, `stateDiagram-v2`), and explicit edge-case contracts rather than vague placeholders.
- Ensure all relative links resolve cleanly — verified automatically by [`.github/workflows/repo-validation.yml`](.github/workflows/repo-validation.yml).

---

## Pull Request Workflow & Checklist

1. Fork the repository and create your branch from `main`.
2. Ensure all documentation links and CI validation scripts pass locally.
3. Fill out every section of the [Pull Request Template](.github/PULL_REQUEST_TEMPLATE.md).
4. Verify zero secrets or large media binaries are staged (`git status` & `git diff --cached`).
5. Respond constructively to review comments; squash/rebase cleanly when requested.

---

## Licensing & Attribution

By submitting a contribution to MOTIONIX, you agree that your contribution is licensed under the project's [Apache License 2.0](LICENSE) (inbound = outbound), and that you have the legal right to submit the code, documentation, shaders, or assets under those terms. See [`docs/licensing-and-compliance.md`](docs/licensing-and-compliance.md) for third-party asset and codec rules.
