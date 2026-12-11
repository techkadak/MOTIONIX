# Data Persistence & Storage Architecture

## 1. Persistence Strategy Overview

MOTIONIX separates **structured relational project data**, **lightweight user preferences**, **binary cache/proxy artifacts**, and **crash-safe autosave journals** across dedicated storage boundaries:

| Store | Technology | Stored Data | Location |
| --- | --- | --- | --- |
| **Project & Timeline Store** | **Room (SQLite, WAL mode)** | Projects, Tracks, Clips, Keyframes, Effects, Audio Envelopes, Templates, Export History | `context.getDatabasePath("motionix.db")` |
| **Settings & Workspace Store** | **Jetpack DataStore (Preferences + Proto)** | Active theme, timeline track height, snap toggle, preview resolution limit, last export preset | `context.filesDir/datastore/` |
| **Crash-Recovery Journal** | **Atomic JSON Write-Ahead Snapshot** | Uncommitted or immediate pre-crash delta snapshots for instant recovery | `context.filesDir/projects/<id>/autosave.json` |
| **Media Cache & Proxies** | **App-Private Cache Files** | Generated proxy MP4s, waveform `.peak` mipmaps, timeline thumbnail sheets, extracted LUT previews | `context.cacheDir/media_cache/<projectId>/` |
| **Downloaded Offline Packs** | **App-Private Files + SHA-256 Manifest** | AI caption ASR models, segmentation models, optional LUT/SFX/template bundles | `context.filesDir/packs/` |

---

## 2. Room Database Entity Relationship Diagram

```mermaid
erDiagram
    PROJECT ||--o{ TRACK : contains
    PROJECT ||--o{ MEDIA_ASSET : references
    PROJECT ||--o{ PROJECT_SNAPSHOT : versions
    PROJECT ||--o{ EXPORT_JOB : outputs
    TRACK ||--o{ CLIP : holds
    CLIP ||--o{ KEYFRAME : animates
    CLIP ||--o{ EFFECT_NODE : applies
    CLIP ||--o{ MASK_SHAPE : masks
    CLIP ||--o{ CAPTION_SEGMENT : subtitles
    CLIP }o--|| MEDIA_ASSET : backed_by

    PROJECT {
        string id PK
        string title
        int width
        int height
        float fps
        string colorSpace
        long durationUs
        long updatedAtEpochMs
        string thumbnailPath
    }

    MEDIA_ASSET {
        string id PK
        string projectId FK
        string sourceUri
        string proxyPath
        string waveformPeakPath
        long sourceDurationUs
        int width
        int height
        float sourceFps
        string codecMime
        boolean isMissing
    }

    TRACK {
        string id PK
        string projectId FK
        string type
        int zIndex
        boolean isMuted
        boolean isLocked
        boolean isHidden
        float volume
    }

    CLIP {
        string id PK
        string trackId FK
        string assetId FK
        long timelineStartUs
        long timelineDurationUs
        long sourceInUs
        long sourceOutUs
        float speedMultiplier
        boolean isReversed
        string blendMode
        string transitionInJson
        string transitionOutJson
    }

    KEYFRAME {
        string id PK
        string clipId FK
        string propertyPath
        long localTimeUs
        float value
        string easingType
        string bezierHandlesJson
    }

    EFFECT_NODE {
        string id PK
        string clipId FK
        string shaderId
        int orderIndex
        boolean isEnabled
        string paramsJson
    }
```

---

## 3. Scoped Storage & URI Relinking Policy

1. **Zero `MANAGE_EXTERNAL_STORAGE`:** MOTIONIX accesses user media via Android `PhotoPicker` and Storage Access Framework (`ACTION_OPEN_DOCUMENT`) plus `takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)`.
2. **Missing Media Detection & Relinking:**
   - On project open, `:core:database` verifies each `MediaAsset.sourceUri` readability asynchronously.
   - If a file was moved or deleted externally (`SecurityException` / `FileNotFoundException`), the timeline marks the clip with a non-blocking **Media Offline** badge and offers a one-tap **Relink Media** dialog preserving all trims, keyframes, effects, and masks.

---

## 4. Portable Project Bundle Format (`.mnx`)

Users can export/archive a full project for backup or cross-device transfer:
- Manifest `project.json` (versioned schema `schemaVersion = 1`)
- Embedded custom `.cube` LUTs, custom `.ttf`/`.otf` fonts, and optional source media copy
- Validated strictly with canonical path checks on import to prevent Zip Slip traversal (see [`SECURITY.md`](../SECURITY.md)).
