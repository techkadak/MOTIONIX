# Video Engine Architecture

The `:engine:timeline` and `:engine:media` modules form the timing, editing, media decoding, and proxy backbone of **MOTIONIX**.

## Documents in This Directory

| Document | Coverage |
| --- | --- |
| [**Timeline Data Model**](timeline-data-model.md) | Microsecond timebase, immutable `TimelineSnapshot`, Ripple/Insert/Slip/Slide math, Undo/Redo Command engine |
| [**Media3, MediaCodec & FFmpeg Boundary**](media3-mediacodec-ffmpeg.md) | Hardware decoder pooling, `SurfaceTexture` frame delivery, background proxy generator, LGPL demux/mux isolation |

## Engineering Guarantees

- **Microsecond Integer Timebase (`Long`):** Eliminates floating-point drift across multi-hour projects and non-integer framerates (`23.976`, `29.97`, `59.94 fps`).
- **Non-Destructive Editing:** Original user media files are never modified in place; every trim, split, reverse, or speed ramp evaluates virtually via timeline mapping functions.
- **Decoder Pool Budget Management:** Android devices expose finite hardware `MediaCodec` video decoder instances (typically 4–16 concurrent instances depending on SoC/resolution); `:engine:media` dynamically claims, warms, and recycles decoders using a lookahead window around the playhead.
