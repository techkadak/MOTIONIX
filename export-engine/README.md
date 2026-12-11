# Export Engine Architecture

The `:engine:export` module drives deterministic, hardware-accelerated video/audio rendering and muxing up to **4K 60fps** (where supported by device hardware) reliably in the background.

## Documents in This Directory

| Document | Coverage |
| --- | --- |
| [**Export Pipeline & 4K Hardware Spec**](export-pipeline-and-4k.md) | `MediaCodecList` probing, zero-copy `InputSurface`, audio mux sync, Foreground Service/WorkManager, thermal & disk guards |
