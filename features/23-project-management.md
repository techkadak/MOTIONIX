# Feature Specification: Project Management, Autosave & Crash Recovery

## 1. Feature Name
Project Management, Autosave, Undo/Redo & Media Relinking

## 2. Purpose
Protect creators' hours of editing work through instant crash-proof autosaving, deep Undo/Redo history, intuitive project organization, missing-media relinking, portable `.mnx` project backups, and transparent cache cleanup.

## 3. Complete Functionality
- **Project Dashboard:** Grid/list view of projects showing cover thumbnail, title, duration, aspect ratio badge, last modified timestamp, and disk footprint; Search, Sort (Modified, Name, Duration), Rename, Duplicate, Delete (with optional proxy purge).
- **Real-Time Autosave & Crash Recovery:** Every timeline command updates an atomic transaction log (`autosave.json` + Room SQLite WAL transaction) so force-close, battery drain, or OS low-memory kill loses at most the active millisecond drag — offering instant seamless resume on relaunch.
- **Version Snapshots:** Manual "Save Checkpoint" / auto-milestones allowing users to revert safely before major experimental edits.
- **Deep Undo / Redo Stack:** 100+ step command-coalesced history inside active sessions.
- **Media Relinking:** Automatically detects moved/deleted source URIs on project open and launches guided **Relink Missing Clip** flow preserving all cuts, keyframes, effects, and color grades intact.
- **Portable `.mnx` Export / Import:** Package project metadata + custom LUTs/fonts (and optionally bundled source clips) into a portable `.mnx` archive.
- **Storage & Cache Manager:** Per-project and global breakdown showing Proxy size, Thumbnail cache, Export cache, and Downloaded AI packs with one-tap safe cache cleanup (never deleting user source media!).

## 4. User Interaction
- Tap `+ New Project` -> pick initial clips or blank canvas preset -> editor opens immediately.
- Long-press or tap `⋮` on any Dashboard card to `Rename`, `Duplicate`, `Export .mnx Backup`, `Inspect Storage`, or `Delete`.

## 5. UI Requirements
- Clean visual project cards with crisp duration pills (`02:41`), resolution badge (`4K 60`), and missing-media warning dot if source files moved.
- Non-blocking Undo/Redo snackbar/history indicator inside Editor top bar.
- Storage Analyzer bar chart inside Settings showing exact MB/GB usage per category.

## 6. Technical Implementation
- Persisted via Room (`PROJECT`, `MEDIA_ASSET`, `PROJECT_SNAPSHOT`) and atomic temp-write-then-rename `autosave.json` ([`architecture/data-persistence.md`](../architecture/data-persistence.md)).
- Undo/Redo runs via compact `TimelinePatch` commands inside `:engine:timeline` ([`video-engine/timeline-data-model.md`](../video-engine/timeline-data-model.md)).
- `.mnx` archive importer validates zip entries against path traversal and decompression bombs.

## 7. Dependencies
- `:core:database` (Room WAL mode)
- `:engine:timeline` (Undo/Redo & snapshots)
- `:feature:dashboard`

## 8. Performance Considerations
- Autosave serializes debounced incremental deltas asynchronously on `@IoDispatcher` (`<= 500ms` debounce) without ever causing frame drops during playback or dragging.
- Orphaned proxy cleanup validates active project references before deleting cache files.

## 9. Testing Requirements
- **Unit Tests:** Simulate mid-write process crash recovery, verify 100-step undo/redo reversibility invariant (`undoAll -> redoAll == finalState`), verify Zip Slip prevention on `.mnx` import, verify missing URI detection.
- **UI Tests:** Verify Rename, Duplicate, Delete confirmation dialog, and Relink flow.

## 10. Completion Criteria
- [ ] Force-killing the app mid-edit restores the exact project timeline state on next launch.
- [ ] Cache cleanup reclaims proxy/thumbnail bytes safely without touching source gallery files.
