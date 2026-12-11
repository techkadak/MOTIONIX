# Feature Specification: 1D/3D `.cube` LUT Support

## 1. Feature Name
1D/3D LUT Import, Management & GPU Sampling (`.cube` Format)

## 2. Purpose
Enable filmmakers, Log-footage shooters (S-Log3, C-Log, Apple Log, D-Log), and creators to import industry-standard `.cube` LUTs, organize favorites, blend intensity non-destructively, and combine technical Rec.709 conversion with creative grading.

## 3. Complete Functionality
- **Custom `.cube` Import:** Import standard Adobe `.cube` 3D LUTs (`17x17x17`, `25x25x25`, `32x32x32`, `33x33x33`, `64x64x64`, `65x65x65`) and 1D `.cube` LUTs from device storage via SAF (`ACTION_OPEN_DOCUMENT`), including batch import from folders/ZIP packs.
- **Technical vs. Creative Slots:** Dedicated **Input/Technical LUT** stage (Log-to-Rec.709 normalization prior to grading wheels) and **Creative Look LUT** stage (applied after primary/wheels/HSL) with independent intensity (`0–100%`).
- **Built-In Starter LUT Pack:** Curated offline-bundled `.cube` creative & camera conversion LUTs.
- **LUT Library Management:** Categories, favorites, custom rename, delete, live preview thumbnails rendered against current playhead frame, and `.mnx` project bundle auto-embedding so shared projects retain custom LUTs.

## 4. User Interaction
- Navigate to `Color -> LUT` -> tap `+ Import .cube` -> pick one or more `.cube` files.
- Tap LUT card to apply -> adjust `Intensity` slider (`0–100%`) -> toggle technical input conversion if shooting flat Log profiles.

## 5. UI Requirements
- Grid/carousel displaying instant frame previews for every LUT in the active category.
- Metadata badge showing LUT dimensions (`33³`) and validation error toast if a corrupted/unsupported file is selected.

## 6. Technical Implementation
- Pure Kotlin streaming `.cube` parser validates `TITLE`, `LUT_1D_SIZE` / `LUT_3D_SIZE`, `DOMAIN_MIN`, `DOMAIN_MAX`, strips comments, enforces bounds (`size in 2..65`, finite floats), and outputs a packed `FloatBuffer` / half-float RGB buffer.
- `:engine:render` uploads the LUT as a hardware-filtered `GL_TEXTURE_3D` (`GL_RGB16F` or `GL_RGB8`, `GL_CLAMP_TO_EDGE`, `GL_LINEAR`) sampled with trilinear (plus optional tetrahedral high-accuracy shader) interpolation ([`color-grading/color-pipeline-and-scopes.md`](../color-grading/color-pipeline-and-scopes.md)).
- Imported `.cube` files copy cleanly into app-private `filesDir/luts/<sha256>.cube` so moving original files in Downloads never breaks projects.

## 7. Dependencies
- `:engine:effects` (`.cube` parser & 3D LUT sampler shader)
- `:engine:render` (`GL_TEXTURE_3D` GPU cache)
- `:core:database` (LUT library catalog)

## 8. Performance Considerations
- Parsed LUT textures cache in GPU VRAM keyed by `lutHash` (typically `< 1 MB` per `33³` LUT), avoiding disk re-parsing during timeline scrubbing.
- Streaming line-by-line parser caps memory overhead during import even for `65³` LUTs (~3.3 MB parsed buffer).

## 9. Testing Requirements
- **Unit Tests:** Test valid `17³` and `33³` `.cube` parsing, `DOMAIN_MIN`/`MAX` normalization, malformed header rejection, `NaN`/`Inf` sanitization, and `LUT_3D_SIZE > 65` zip-bomb memory rejection.
- **Instrumented Tests:** Verify identity `.cube` LUT produces zero visual deviation (`PSNR > 60 dB`) on `GL_TEXTURE_3D` across Adreno and Mali GPUs.

## 10. Completion Criteria
- [ ] Standard `17³`, `33³`, and `65³` `.cube` files import, preview, and export accurately without banding or crashes.
- [ ] Custom imported LUTs survive source file deletion and package cleanly inside `.mnx` project backups.
