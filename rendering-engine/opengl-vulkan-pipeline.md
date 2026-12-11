# OpenGL ES 3.0+ & Vulkan Rendering Pipeline

## 1. Dual-Backend Strategy (OpenGL ES 3.0+ Primary + Vulkan Compute/Render)

| Capability | OpenGL ES 3.0 / 3.2 (Baseline — 100% Devices) | Vulkan 1.1+ (API 29+ High-Performance Path) |
| --- | --- | --- |
| **Video Frame Ingestion** | `SurfaceTexture` -> `GL_TEXTURE_EXTERNAL_OES` -> Sampler External transform matrix | `AHardwareBuffer` (`VK_ANDROID_external_memory_android_hardware_buffer`) |
| **Effect / Filter DAG** | Multi-pass ping-pong `FBO` (`GL_RGBA8` / `GL_RGBA16F`) | `VkRenderPass` subpasses + barrier-synchronized compute passes |
| **3D LUT Sampling** | Hardware-filtered `GL_TEXTURE_3D` (`sampler3D`) | `VK_IMAGE_TYPE_3D` sampled image |
| **Heavy Compute (Optical Flow, Scopes, Histogram)** | GLES 3.1 Compute Shader (`glDispatchCompute`) or fragment downsampling | Vulkan Compute Pipelines (`VkQueue` async compute) |
| **Export Surface Bridge** | Shared `EGLContext` rendering directly into `MediaCodec` `InputSurface` | `ANativeWindow` / `VkSwapchainKHR` backed by `MediaCodec` surface |

---

## 2. Per-Frame Render DAG Execution Order

```mermaid
flowchart TB
    OES["Decoded Video Frame\n(OES External Texture)"] --> Ingest["Pass 1: OES->RGBA + Matrix ST + Color Space Linearize"]
    Ingest --> ChromaMask["Pass 2: Chroma/Luma Key & Bezier/Geometric Mask Alpha"]
    ChromaMask --> ColorGrade["Pass 3: Exposure, WB, LGG Wheels, Curves, HSL, 3D LUT"]
    ColorGrade --> ClipVFX["Pass 4: Clip VFX Stack (Blur, Glow, Glitch, Distortion)"]
    ClipVFX --> Transform["Pass 5: Keyframed 2D/3D Transform + Blend Mode Composite"]
    Transform --> Transition["Pass 6: Dual-Input Transition Shader (if A/B overlap)"]
    Transition --> AdjLayer["Pass 7: Adjustment Layers + Motion Graphics / Text Overlays"]
    AdjLayer --> Out["Output Blit -> Display SurfaceView OR MediaCodec Encoder InputSurface"]
```

---

## 3. FBO Ping-Pong Texture Pool & Precision

1. **Texture Pooling (`RenderTexturePool`):**
   - Keys pooled FBOs by `(width, height, internalFormat)`.
   - Export and Preview allocate only the minimal active ping-pong buffers (typically 3–5 FBOs total) rather than per-clip FBOs.
2. **High-Dynamic Color Precision (`RGBA16F`):**
   - When color grading, HDR/10-bit HLG/PQ clips, or heavy glow/halation passes are active, intermediate FBOs use **`GL_RGBA16F`** (half-float, when `EXT_color_buffer_half_float` is present) to prevent 8-bit banding in shadows and highlights.
   - Falls back gracefully to `GL_RGBA8` on legacy low-end GPUs.

---

## 4. Adaptive Preview Resolution & Thermal Throttling

- **Preview Resolution Tiers:** User-selectable or Auto (`Original`, `1080p`, `720p`, `540p`). During interactive scrubbing or heavy 4+ layer stacks on mid-range GPUs, `:engine:render` dynamically halves internal preview FBO scale while keeping **UI crispness and 100% full resolution on export**.
- **Thermal Monitoring:** Integrates `PowerManager.OnThermalStatusChangedListener` (API 29+): at `THERMAL_STATUS_SEVERE`, preview automatically caps preview fps to `30fps` and lowers preview FBO resolution to avoid OS thermal kill during long editing sessions.
