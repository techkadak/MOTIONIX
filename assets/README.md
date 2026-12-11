# Assets & Offline Creative Packs

This directory defines how bundled and downloadable creative assets (fonts, `.cube` LUTs, Lottie overlays, sound effects, and template bundles) are organized, licensed, and size-budgeted for **MOTIONIX**.

---

## Bundled vs. On-Demand Offline Packs

To keep the core APK download lightweight (`<= 60 MB` target excluding optional native AI packs), assets are split into two tiers:

| Tier | Delivery | Examples |
| --- | --- | --- |
| **Tier 1: Core Bundled (`src/main/assets`)** | Packaged inside APK | Essential GLSL shaders, 8 curated typography families (SIL OFL), 10 starter cinematic `.cube` LUTs, vector UI icons, basic SFX transitions |
| **Tier 2: Downloadable Offline Packs** | Downloaded once on user request, SHA-256 verified, stored locally for permanent offline use | Extended LUT collections, curated royalty-free music/SFX packs, Lottie lower-third bundles, Whisper/Matting AI model weights |

---

## Planned Directory Organization

```text
assets/
├── README.md                 # This specification
├── fonts/                    # SIL OFL 1.1 / Apache-2.0 typography packs + license manifests
├── luts/                     # Built-in 17x17x17 / 33x33x33 .cube creative & film emulation LUTs
├── shaders/                  # Pre-validated GLSL ES 3.0+ & SPIR-V effect/transition shaders
├── templates/                # Starter .mnx-template definitions & metadata
└── audio-sfx/                # CC0 / verified royalty-free UI & transition whooshes/risers
```

---

## Asset Provenance & Licensing Rules

Every binary asset committed in future phases **must**:
1. Include a clear `PROVENANCE.md` or license file (`CC0`, `SIL OFL 1.1`, `MIT`, or `Apache-2.0`) inside its subfolder.
2. Never include copyrighted audio, scraped LUTs, or commercial fonts lacking open redistribution permission.
3. Enforce size limits (prefer `.cube` size `17`/`33` for bundled LUTs, `.webp`/vector for thumbnails, `.ogg`/`.opus` for SFX).
