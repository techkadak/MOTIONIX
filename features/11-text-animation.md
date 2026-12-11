# Feature Specification: Typography & Kinetic Text Animation

## 1. Feature Name
Rich Typography & Kinetic Text Animation

## 2. Purpose
Enable creators to craft polished titles, social hooks, lyric videos, curved badges, and kinetic typography with custom fonts, rich styling, and per-character/per-word animated motion.

## 3. Complete Functionality
- **Rich Typography Styling:** Bold/Italic/Underline/All-Caps, Font Size, Letter Spacing, Line Height, Alignment, Multi-Stop Gradient Text Fill, Outline/Stroke (width & color), Outer Glow, Multi-Layer Drop Shadow (angle, distance, blur, color), and Background Pill/Box (corner radius, padding, opacity).
- **Custom Font Support:** Bundled curated SIL OFL / Apache-2.0 fonts plus custom `.ttf` / `.otf` font file import from device storage.
- **Curved & Path Text:** Circular arc and freeform Bezier curve text layout.
- **Kinetic Text Animators:** Modular **In**, **Out**, and **Loop** text presets driving per-character, per-word, or per-line staggered opacity, scale, slide, typewriter, tracking, blur-in, and bounce animations with adjustable overlap/stagger timing.
- **Text Templates:** Pre-styled title cards, social callouts, subscribe/tag banners, and lyric presets.

## 4. User Interaction
- Tap `Text -> Add Text` -> type inline via clean overlay keyboard sheet -> drag/pinch/rotate directly on preview canvas with center-snap guides.
- Switch between `Font`, `Style`, `Bubble/Box`, `Curve`, `Animation (In/Out/Loop)`, and `Keyframe` tabs.

## 5. UI Requirements
- Live preview font picker with Search, Favorites, and `+ Import Font` button.
- Clear dual-handle In/Out duration slider inside the Animation sheet showing exact millisecond stagger overlap.
- Text layer tracks clearly display text snippet text inside the timeline pill.

## 6. Technical Implementation
- Uses Android `Skia` / `StaticLayout` / `Paint` glyph path layout inside `:engine:animation` to compute per-glyph bounding quads and character/word indices, rasterizing high-DPI glyph atlases or per-character textures uploaded to `:engine:render` ([`motion-graphics/animation-and-vector-engine.md`](../motion-graphics/animation-and-vector-engine.md)).
- Supports direct `Transform2D` keyframing plus staggered per-glyph shader/matrix evaluation so text remains razor-sharp even during zoom-in scale animations up to 4K.

## 7. Dependencies
- `:engine:animation`
- `:engine:render`
- `:core:database` (imported font registry)

## 8. Performance Considerations
- Glyph atlases only re-rasterize when text string, font, or base stroke/shadow changes — per-frame position/scale/opacity/rotation/blur animators evaluate purely on GPU quads (`< 0.3ms` per text layer).
- Supports `10+` simultaneous animated text/caption layers at 60fps preview.

## 9. Testing Requirements
- **Unit Tests:** Per-character/word/line stagger timing curve math, RTL (Arabic/Hebrew) and multi-script Devanagari/Hindi Unicode grapheme cluster splitting safety (never breaking ligatures or combining marks!).
- **Instrumented Tests:** Golden-frame test verifying outlines, shadows, gradients, and curved path text render cleanly at `1080p` and `4K`.

## 10. Completion Criteria
- [ ] Multi-script text (Latin, Devanagari/Hindi, Emoji, RTL) renders accurately without clipping glyphs or breaking ligatures.
- [ ] Custom `.ttf`/`.otf` fonts import offline and embed safely in `.mnx` project exports.
