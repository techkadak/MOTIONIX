# Feature Specification: Multitrack Audio Editing & DSP

## 1. Feature Name
Multitrack Audio Editing, DSP & Voiceover Studio

## 2. Purpose
Deliver crystal-clear, distortion-free multitrack sound design on mobile — covering music beds, dialogue leveling, voiceover recording, noise suppression, auto-ducking, beat-synced cutting, and pitch-preserved speed ramping.

## 3. Complete Functionality
- **Multitrack Audio Mixer:** Unlimited audio tracks with individual Volume (`-inf` to `+12 dB`), Stereo Pan (`L100 .. R100`), Mute, Solo, and Master Bus Peak/RMS metering with lookahead brickwall limiter (`-0.3 dBFS`).
- **Audio Envelopes & Keyframes:** Volume keyframes, Fade-In / Fade-Out handles (linear, logarithmic, S-curve), and automatic paired transition crossfades.
- **Real-Time DSP Rack per Clip/Track:**
  - *5-Band Parametric EQ* (with presets: *Podcast Voice, Bass Boost, Treble Crisp, Phone Filter, De-Muffle*).
  - *Voice Isolation / Noise Reduction* (offline RNN/spectral denoiser removing background fan/hum/street noise).
  - *Dynamics Compressor* (Threshold, Ratio, Attack, Release, Makeup Gain).
  - *Pitch Shift & Time Stretch* (WSOLA pitch preservation on speed edits + manual `-12` to `+12` semitone creative shifter).
- **Smart Auto-Ducking:** Sidechain trigger automatically attenuates background music when Voiceover or Dialogue track becomes active.
- **Beat Detection & Sync Markers:** Automatic transient/beat detection generating snap-ready markers directly on music clips.
- **Voiceover Recording:** Sample-accurate live microphone capture synced to timeline playback with 3-2-1 countdown and optional headphone monitor toggle.
- **Audio Extraction & Music Import:** Detach audio from any video clip; import `MP3`, `AAC/M4A`, `WAV`, `FLAC`, `OGG`.

## 4. User Interaction
- Drag fade handles at upper corners of audio clips on timeline.
- Tap `Beats` on a music clip to generate rhythmic beat dots along the waveform for rapid beat-cut alignment.
- Tap `Record Voiceover` -> tap mic button -> see live waveform grow on a new `VO` track synced to video preview.

## 5. UI Requirements
- Crisp multi-resolution waveform rendering inside timeline audio blocks (`MinMax` peak bars reflecting volume gain changes visually!).
- Clean vertical mixer faders with green/amber/red dBFS peak bars and clip-indicator LEDs.
- Interactive 5-band frequency response curve canvas for EQ editing.

## 6. Technical Implementation
- Native C++20 engine powered by **Google Oboe** (`AAudio` / `OpenSL ES`) running at `48kHz` stereo float32 inside `:engine:audio` ([`audio-engine/audio-dsp-and-mixer.md`](../audio-engine/audio-dsp-and-mixer.md)).
- Lock-free SPSC ring buffers feed decoded/resampled PCM chunks to the real-time `AudioThread`.
- Offline export uses the exact same C++ float32 DSP & mixer graph to render deterministic audio frames directly into the `MediaCodec` AAC encoder.

## 7. Dependencies
- `:engine:audio` (Oboe, WSOLA, Biquad EQ, Compressor, Denoiser, Beat Detector)
- `:engine:media` (Audio `MediaCodec` decoding & PCM extraction)
- `:core:database` (Waveform `.peak` mipmap file cache)

## 8. Performance Considerations
- Zero heap allocations, zero locks, and zero JNI calls inside Oboe's real-time audio callback.
- Waveform peak scanning happens once on asset import and saves compact `.peak` mipmap files (`~50 KB` per 5-minute song).

## 9. Testing Requirements
- **Unit Tests:** DSP biquad stability, compressor gain curve math, sidechain ducking envelope attack/release timing, WSOLA zero-NaN invariants.
- **Instrumented Tests:** 10-minute multitrack audio/video export sync test verifying drift `< 15ms` and zero clipped peaks above `0 dBFS`.

## 10. Completion Criteria
- [ ] Zero audible clicks, pops, or buffer underruns during playback and scrubbing.
- [ ] Voiceover recording aligns accurately with timeline video without manual shifting.
- [ ] Auto-ducking, EQ, Denoiser, and Beat Detection operate 100% offline.
