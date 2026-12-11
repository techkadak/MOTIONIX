# AI Studio Models & On-Device Inference Pipelines

## 1. Execution Philosophy: Offline-First Modular Model Packs

To keep the base MOTIONIX APK lean while supporting powerful local AI without cloud lock-in:
- **Core Runtime Included:** Lightweight inference runners (`LiteRT / TensorFlow Lite` GPU & NNAPI delegates, `MediaPipe` tasks, `Whisper.cpp` INT8/FP16 quantized runtime).
- **On-Demand Offline Packs:** Users download only the model packs they want (e.g., *Multilingual Captions Pack*, *High-Precision Portrait Matting*, *Optical Flow Fast/Pro*) verified via **SHA-256 checksums** and stored in `filesDir/packs/`. Once cached, **100% of execution runs locally offline**.

---

## 2. On-Device AI Feature Pipelines

| AI Capability | Runtime & Model Architecture | Hardware Acceleration & Fallback |
| --- | --- | --- |
| **AI Auto-Captions (ASR)** | Quantized `Whisper` (`tiny`/`base`/`small` multilingual) with VAD (Voice Activity Detection) segmentation & word-level timestamp alignment | NEON / ARMv8.2 dotprod CPU / NNAPI; produces `.srt`/`.vtt`/`.ass` + kinetic caption clips |
| **AI Background Removal & Matting** | Real-time segmentation model (`MODNet` / `MediaPipe Selfie/Object Segmenter`) + temporal EMA alpha smoothing + guided edge filter for hair | TFLite GPU Delegate (`GL_TEXTURE_2D` zero-copy alpha mask output) -> XNNPACK CPU fallback |
| **Optical Flow Slow-Motion** | Dense motion-vector estimator (`DIS` / Vulkan compute pyramid block-matching + lightweight neural refiner) synthesizing intermediate `t in (0,1)` frames | Vulkan Compute / GLES 3.1 Compute -> Frame Blending fallback on low-RAM devices |
| **Smart Auto-Reframe** | Lightweight subject/face/saliency tracker computing smooth damped pan/crop keyframe paths when converting `16:9` -> `9:16` or `1:1` | Runs at 5–10fps sample intervals + cubic spline smoothing |
| **Smart Cut & Silence Remover** | Energy + VAD speech probability scanner identifying dead air, coughs, and jump-cut boundaries for one-tap ripple cleanup | Pure DSP + lightweight VAD (< 1x real-time latency) |
| **AI Scene / Shot Detection** | Color histogram + perceptual hash delta scanner splitting raw footage automatically at hard scene cuts | Fast background decode thread |
| **AI Video Enhancement / Upscale** | Lightweight edge-preserving super-resolution & de-noise shader/model (`FSRCNN` / `ESRGAN-lite`) with thermal budget caps | Vulkan / TFLite GPU Delegate |

---

## 3. Hybrid Generative / AI Video Creation Adapter

For generative AI Video Creation tools (e.g., AI storyboard-to-video, text-to-b-roll, or AI voice synthesis) that exceed mobile NPU limits:
- Defined behind an abstract `GenerativeMediaProvider` interface supporting pluggable local or user-configured API endpoints.
- **Explicit Privacy Consent Gate:** Zero media, audio, or prompts ever leave the device unless the user explicitly invokes a cloud-assisted generative tool and reviews the outbound data notice.
- All generated clips land directly as standard offline `MediaAsset` items on the multitrack timeline.
