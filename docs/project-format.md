# `.motionix` Project Format Specification

Complete persistence schema, Room entities, and portable `.motionix` project archive specification are documented in [`../architecture/data-persistence.md`](../architecture/data-persistence.md).

## Archive Layout (`.motionix` / `.zip`)
- `manifest.json` — Schema version (`schemaVersion = 1`), project ID, canvas dimensions, fps, SHA-256 asset checksums, `includeMedia` flag.
- `project.json` — Complete serialized `Project` graph (tracks, clips, keyframes, masks, effects, transitions, captions, markers).
- `luts/` — Custom imported `.cube` files referenced by the project.
- `fonts/` — Custom imported `.ttf`/`.otf` typography files referenced by text layers.
- `media/` *(optional)* — Source media files only when user explicitly selects **Export Project with Media**.
