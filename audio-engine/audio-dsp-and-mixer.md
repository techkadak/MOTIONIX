# Multitrack Audio Engine, DSP & Mixer Specification

## 1. Real-Time Signal Flow (Float32 PCM Bus)

```mermaid
flowchart LR
    ClipPCM["Decoded Clip PCM\n(Resampled to 48kHz Float32)"] --> Speed["WSOLA Time-Stretch\n(If Speed != 1.0 & Pitch Preserve)"]
    Speed --> ClipDSP["Per-Clip Chain:\nFade In/Out -> Keyframed Gain -> Pan -> 5-Band EQ -> Denoiser"]
    ClipDSP --> TrackBus["Track Mixer Bus\n(Mute / Solo / Track Volume)"]
    TrackBus --> Ducking["Sidechain Auto-Ducking\n(Voiceover -> Music Bus Gain Reduction)"]
    Ducking --> MasterBus["Master Bus:\nMaster Gain -> Soft-Knee Compressor -> Brickwall Limiter (-0.3 dBFS)"]
    MasterBus --> Out["Oboe Low-Latency Output (Preview) OR AAC Encoder (Export)"]
```

---

## 2. Core Capabilities & Engineering Rules

| Subsystem | Technical Design |
| --- | --- |
| **Output Driver** | Google **Oboe** (`AAudio` on API 27+, `OpenSL ES` fallback) configured at native device sample rate (`48000 Hz`, Stereo `Float32`) with lock-free SPSC ring buffers (`AudioThread` never allocates heap or blocks on mutexes). |
| **Time-Stretching & Pitch** | **WSOLA** (Waveform Similarity Overlap-Add) in C++20 for `0.25x .. 4.0x` speed ramps when *Preserve Pitch* is enabled; linear cubic resampler when pitched SFX mode is toggled. |
| **Parametric EQ & Dynamics** | Biquad IIR filter cascade (High-Pass, Low-Shelf, 2x Peaking Mids, High-Shelf) + RMS/Peak Compressor + Brickwall Lookahead Limiter preventing master clipping during loud multi-clip overlaps. |
| **Voice Isolation / Noise Reduction** | Lightweight real-time spectral/RNN denoiser (`RNNoise`-class frame size `480 samples @ 48kHz = 10ms`) reducing fan/wind/room hiss cleanly offline. |
| **Auto-Ducking** | Configurable sidechain trigger (`Trigger Track = Voiceover`, `Target = Music`, threshold `-24dB`, duck amount `-12dB`, attack `80ms`, release `350ms`). |
| **Beat Detection & Markers** | Spectral flux onset energy detector running asynchronously on music import to auto-generate snap-ready timeline beat markers. |
| **Voiceover Recording** | Low-latency Oboe capture stream synced directly to playback `masterClockUs` (with user-selectable countdown & acoustic headphone monitoring toggle). |
| **Waveform Peak Mipmaps** | Multi-resolution `(min, max)` peak pyramids stored in `.peak` cache files (`256`, `1024`, `4096` samples/bucket) enabling 60fps zoomable waveform drawing without scanning PCM files. |
