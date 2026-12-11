# Feature Specification: Cinematic Filters & Film Emulation

## 1. Feature Name
Cinematic Filters & Film Emulation

## 2. Purpose
Give creators instant one-tap cinematic color looks, analog film stocks, grain, halation, and split-toning presets with adjustable intensity and stacking compatibility over primary grading.

## 3. Complete Functionality
- **Curated Filter Collections:** *Cinema Film* (Kodak/Fuji-inspired warm & cool emulsions), *Moody & Noir* (high-contrast silver monochrome, bleach bypass), *Vibrant & Lifestyle* (golden hour, crisp travel, teal & orange), *Retro & Analog* (70s fade, Polaroid matte, Super 8).
- **Procedural Analog Texture Controls:** Optional coupled **35mm/16mm Film Grain** (size, roughness, luma-weighted shadows), **Halation**, and **Optical Vignette** (roundness, feather, midpoint).
- **Master Intensity & Apply-to-All:** Continuous `0–100%` filter mix slider plus one-tap **Apply to All Clips** (or auto-place on an Adjustment Layer spanning the project).
- **Filter Comparison:** Press-and-hold **Before/After** toggle on preview monitor to compare original vs filtered output instantly.

## 4. User Interaction
- Open `Filters` tool tab -> browse categorized horizontal carousel with live preview thumbnails sampled from the current clip frame.
- Tap filter -> adjust intensity slider -> optionally fine-tune Grain / Vignette sub-sliders or apply across all clips.

## 5. UI Requirements
- Thumbnail filter carousel caching thumbnails asynchronously at `160x90` to maintain instant horizontal scrolling.
- Favorite star pin and "Recently Used" tab for fast creator workflow.
- Split-screen / Hold-to-Compare HUD pill on the preview monitor.

## 6. Technical Implementation
- Implemented cleanly in `:engine:effects` combining parametric color transform matrices / embedded compact `17x17x17` 3D LUTs with optional procedural film grain & vignette pass in one unified GLSL fragment shader ([`color-grading/color-pipeline-and-scopes.md`](../color-grading/color-pipeline-and-scopes.md)).
- Executes after primary exposure/white-balance correction so creators can balance uneven clips first without breaking the filter aesthetic.

## 7. Dependencies
- `:engine:effects`
- `:engine:render`
- `:core:model` (`FilterPresetSpec`)

## 8. Performance Considerations
- Single-pass execution on GPU (`< 0.8ms` per frame at `1080p` on mid-range GPUs).
- Preview thumbnail strip renders lazily offscreen using a shared thumbnail FBO rather than spinning up extra MediaCodec decoders.

## 9. Testing Requirements
- **Unit Tests:** Filter preset deserialization, intensity clamping `[0f..1f]`, "Apply to All" command undo atomicity.
- **Instrumented Tests:** Golden-frame color verification ensuring neutral gray remains balanced on B&W/matte filters without alpha corruption.

## 10. Completion Criteria
- [ ] All categorized filters render cleanly in real time with `0–100%` blend parity.
- [ ] Apply-to-All and Before/After comparison work seamlessly without stalling playback.
