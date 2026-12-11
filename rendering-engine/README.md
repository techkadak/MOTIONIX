# Rendering Engine Architecture

The `:engine:render` module owns all GPU frame composition, shader orchestration, offscreen Framebuffer Object (FBO) ping-pong pools, and Vulkan compute bridges for **MOTIONIX**.

## Documents in This Directory

| Document | Coverage |
| --- | --- |
| [**OpenGL ES & Vulkan Pipeline**](opengl-vulkan-pipeline.md) | EGL shared contexts, multi-pass FBO DAG, Vulkan compute path, `AHardwareBuffer` interop, thermal scaling |

## Design Goals

- **Consistent Output Parity:** Real-time viewport preview and final 4K hardware export execute the **exact same render DAG** and shader programs, guaranteeing "what you grade is what you export."
- **Zero-Copy Frame Flow:** Ingests `MediaCodec` video directly from `GL_TEXTURE_EXTERNAL_OES` / `AHardwareBuffer` and outputs directly into `EGLSurface` (`SurfaceView` or `MediaCodec.createInputSurface()`).
- **Predictable Memory Budget:** Reuses pooled `RGBA8` / `RGBA16F` FBO textures by resolution bucket instead of allocating textures per frame.
