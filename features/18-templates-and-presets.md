# Feature Specification: Templates, Presets & Reusable Bundles

## 1. Feature Name
Templates, Effect/Text/Color Presets & Reusable Project Bundles

## 2. Purpose
Enable beginners to produce cinematic edits in seconds using slot-based video templates while empowering power users to save, reuse, and share their own custom color grades, text animations, and multi-effect presets offline.

## 3. Complete Functionality
- **Replaceable Media Slot Templates (`.mnx-template`):** Pre-timed timelines containing beat-synced cuts, transitions, speed ramps, motion graphics, and audio beds with clearly labeled replaceable clip placeholders (`Slot 1: 2.5s`, `Slot 2: 1.2s`).
- **Modular Custom Presets:**
  - *Color & LUT Presets:* Save primary grading + wheels + curves + HSL + LUT intensity as a one-tap reusable look.
  - *Text Style & Animation Presets:* Save font, stroke, shadow, pill style, and kinetic animations.
  - *VFX Stack Presets:* Save custom multi-effect chains and keyframe envelopes.
- **Smart Duration Fit:** Automatically trims/loops or adjusts user clips to match template slot lengths (with manual slip-adjust inside each slot).
- **Offline Pack Support & Export/Import:** Bundle custom templates/presets cleanly into shareable `.mnx-template` archives for offline distribution.

## 4. User Interaction
- Browse `Templates` tab on Dashboard -> preview template demo -> tap `Use Template` -> pick N clips from Media Picker -> land directly in simplified Slot Replacer OR tap `Open in Full Studio` to customize every layer.
- Inside Studio Editor, tap `Save as Preset` inside Color, Text, or VFX drawers to store custom presets under `My Presets`.

## 5. UI Requirements
- Slot timeline strip at bottom of Template Replacer showing green checkmarks for filled slots and clip duration requirements.
- Instant live template preview before applying.
- Preset organizer with search, categories, rename, and delete.

## 6. Technical Implementation
- Serialized using versioned Kotlin Serialization JSON (`TemplateSchema v1`) referencing relative bundle assets (`fonts/`, `luts/`, `sfx/`), normalized slot durations, and relative keyframe percentages (`normalizedTime in [0f..1f]`) so presets adapt proportionally across clips of varying lengths!
- Stored locally in Room (`TemplateEntity` / `PresetEntity`) with optional Firebase metadata sync when user signs in ([`firebase/auth-and-security-architecture.md`](../firebase/auth-and-security-architecture.md)).

## 7. Dependencies
- `:core:database` & `:core:model`
- `:engine:timeline` (template hydration & slot replacement)
- `:feature:dashboard`

## 8. Performance Considerations
- Template thumbnails load lazily as WebP/vector previews; hydrating a 20-slot template executes in `< 50ms` on background dispatcher.
- Import validates archive entry sizes and canonical paths (preventing Zip Slip).

## 9. Testing Requirements
- **Unit Tests:** Normalized `[0..1]` keyframe scaling onto `1s` vs `10s` clips, schema version backward compatibility, Zip Slip rejection on crafted template imports.
- **UI Tests:** Complete end-to-end template slot selection -> full timeline handoff test.

## 10. Completion Criteria
- [ ] Creators can fill templates, adjust clip slip offsets, and open full timeline editing seamlessly.
- [ ] User-saved Color, Text, and VFX presets persist offline across app updates.
