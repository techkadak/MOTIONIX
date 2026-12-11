# MOTIONIX Domain Glossary

Standardized engineering vocabulary used across MOTIONIX architecture, engine, and feature specifications.

| Term | Definition |
| --- | --- |
| **PTS (Presentation Timestamp)** | Microsecond (`Long`) timestamp specifying exact frame display time relative to clip or timeline origin. |
| **DTS (Decoding Timestamp)** | Microsecond timestamp indicating when a compressed frame must enter the decoder (differs from PTS when B-frames exist). |
| **GOP (Group of Pictures)** | Sequence of I, P, and B video frames between keyframes; long GOPs slow down reverse scrubbing unless proxies are generated. |
| **Proxy Media** | Lightweight intra-friendly (`720p`/`540p`, short GOP) transcode used for fluid multitrack timeline scrubbing while exporting from full-resolution originals. |
| **OES Texture (`GL_TEXTURE_EXTERNAL_OES`)** | OpenGL ES texture target bound to `SurfaceTexture` for zero-copy ingestion of hardware `MediaCodec` decoded video frames. |
| **FBO (Framebuffer Object)** | Offscreen GPU render target used in ping-pong chains to execute multi-pass VFX, LUTs, color grading, and masks before screen or encoder output. |
| **DAG (Directed Acyclic Graph)** | Render/Audio node evaluation graph ensuring deterministic, cycle-free compositing of tracks, masks, effects, and adjustment layers. |
| **Adjustment Layer** | Timeline layer whose VFX/color pipeline affects all rendered video/graphic layers beneath it at a given PTS. |
| **3D LUT (`.cube`)** | 3D lookup table mapping `(R, G, B)` input triplets to graded `(R', G', B')` output coordinates via trilinear or tetrahedral GPU interpolation. |
| **Lift / Gamma / Gain** | 3-way tonal color correction affecting shadows (Lift), midtones (Gamma), and highlights (Gain). |
| **Chroma Key & Spill Suppression** | Alpha masking based on hue/chroma distance (e.g., green/blue screen) combined with edge despill to remove reflected background tint. |
| **Keyframe & Easing Curve** | Time-indexed property value plus interpolation function (Linear, Hold, Cubic Bezier, Spring) driving smooth animation. |
| **Speed Ramp (Time Remapping)** | Non-linear mapping of timeline playback time to source media PTS via continuous speed/bezier curves. |
| **Optical Flow** | Motion-vector estimation between adjacent video frames used to synthesize intermediate frames for smooth slow motion. |
| **Ripple Edit** | Timeline trim/delete/insert operation that automatically shifts downstream clips to close gaps or preserve sync. |
| **Slip / Slide Edit** | *Slip* shifts source in/out points without moving timeline bounds; *Slide* shifts a clip across adjacent clips while adjusting neighbor trims. |
| **Audio Ducking** | Automated gain reduction on background music/SFX tracks triggered by energy/presence on a dialogue or voiceover bus. |
| **WSOLA** | Waveform Similarity Overlap-Add algorithm enabling time-stretching (speed changes) without shifting vocal pitch. |
| **Scoped Storage / SAF** | Android security model restricting apps to app-private directories and user-granted `MediaStore` / Storage Access Framework URIs. |
