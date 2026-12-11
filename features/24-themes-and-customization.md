# Feature Specification: Themes & Studio Workspace Customization

## 1. Feature Name
Themes, Material You & Studio Workspace Customization

## 2. Purpose
Provide a comfortable, eye-friendly, customizable editing environment tailored to OLED battery efficiency, color-grading accuracy, left/right-handed ergonomics, and Android Material You personalization.

## 3. Complete Functionality
- **Studio Theme Presets:**
  - *Studio Neutral Dark (Default):* Calibrated neutral charcoal (`#121316`) minimizing chromatic bias during color grading.
  - *True AMOLED Black:* Pure `#000000` canvas maximizing OLED battery savings in dark studios.
  - *High-Contrast Studio Light:* Crisp daylight workspace for outdoor shooting/bright environments.
  - *Material You Dynamic Color:* Android 12+ (`API 31+`) wallpaper-derived accent tokens while keeping the preview viewport border color-neutral (`#0D0D0F`).
- **Workspace Layout & Track Density:** Adjustable Timeline Track Height (`Compact`, `Standard`, `Expanded`), Adjustable Preview-to-Timeline vertical splitter drag handle, and Right/Left-Handed Export & Dock layout toggle.
- **Playback & Preview Preferences:** Preview Resolution Cap (`Auto`, `1080p`, `720p`, `540p`), Auto-Proxy threshold (`Always for 4K`, `Ask`, `Off`), Safe-Area guide presets (`None`, `16:9 Title Safe`, `9:16 Reels/Shorts`, `Rule of Thirds`), and Haptic Feedback toggle.

## 4. User Interaction
- Open `Settings -> Appearance & Workspace` to switch themes instantaneously with zero app restart.
- Drag the horizontal splitter handle between Preview Monitor and Transport Bar inside the Studio Editor to expand timeline visibility for complex multi-track audio/VFX edits.

## 5. UI Requirements
- Live mini preview cards showing each theme palette before tapping.
- Instant `CompositionLocalProvider` reactive recomposition updating colors smoothly across Compose trees.

## 6. Technical Implementation
- Theme enums, workspace preferences, and gesture settings persist inside Jetpack **DataStore** (`UserPreferencesDataStore`) ([`architecture/data-persistence.md`](../architecture/data-persistence.md)).
- Consumed via `@Singleton` `StateFlow<UserPreferences>` mapped cleanly into `MotionixTheme` in `:core:ui` ([`ui-ux/design-system-and-themes.md`](../ui-ux/design-system-and-themes.md)).

## 7. Dependencies
- `:core:datastore`
- `:core:ui` (`MotionixTheme`, color tokens, custom typography)
- `:feature:settings` & `:feature:editor`

## 8. Performance Considerations
- Theme & layout switches mutate lightweight `StateFlow` tokens and complete recomposition within `< 16ms` without tearing down `EGLContext` or stopping timeline playback.

## 9. Testing Requirements
- **Unit Tests:** DataStore serialization defaults and migration compatibility.
- **UI Tests:** Verify theme switching updates surface tokens and preserves preview isolation; verify splitter drag bounds clamping.

## 10. Completion Criteria
- [ ] All four theme modes render cleanly with accessible contrast ratios (`>= 4.5:1` for text).
- [ ] Preview monitor border remains color-neutral even under vivid Material You dynamic palettes.
