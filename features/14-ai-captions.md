# Feature Specification: AI Auto-Captions & Subtitle Editor

## 1. Feature Name
AI Auto-Captions & Multi-Language Subtitle Editor

## 2. Purpose
Automatically transcribe spoken dialogue and voiceovers completely offline into frame-synced, word-level animated captions and industry-standard subtitle files for social shorts, tutorials, and cinematic films.

## 3. Complete Functionality
- **Offline Speech-to-Text Transcription:** Uses quantized on-device ASR (`Whisper.cpp` INT8/FP16 + VAD) across multiple downloadable language packs (English, Hindi/Hinglish, Spanish, and global languages).
- **Word-Level Timestamps:** Aligns per-word start/end timestamps enabling dynamic **Active Word Highlight**, bounce-pop, and karaoke color sweep animations.
- **Batch Subtitle Editor:** Dedicated list editor to fix typos, split/merge subtitle segments, adjust timing offsets, or search-and-replace words without touching timeline drag handles manually.
- **Viral & Broadcast Styling:** One-tap caption templates (bold uppercase pop, rounded highlight pill, subtle cinematic bottom subtitle) reusing the `:engine:animation` typography renderer.
- **Subtitle Import / Export:** Import `.srt`, `.vtt`, and `.ass` tracks; export clean `.srt` / `.vtt` sidecar files alongside or independent of video renders.

## 4. User Interaction
- Tap `Text -> Auto Captions` -> choose source (`All Audio`, `Voiceover Track`, or `Selected Clip`) and language pack -> tap `Generate`.
- Review generated captions in the synchronized **Batch Text Editor**; tap any word to seek playhead directly to that exact syllable.

## 5. UI Requirements
- Clean dual-view option: Timeline caption blocks + vertical scrollable script/caption editor synced to playback.
- Language pack selector showing download size and **Installed Offline** checkmark.

## 6. Technical Implementation
- `:engine:audio` extracts mixed `16kHz` mono float32 PCM from the selected timeline range cleanly into memory/temp ring buffer.
- `:engine:ai` executes VAD chunking + `Whisper.cpp` native inference via JNI ([`ai-studio/ai-models-and-pipelines.md`](../ai-studio/ai-models-and-pipelines.md)), emitting `CaptionSegment` records containing word-level token timestamps persisted in Room (`CAPTION_SEGMENT`).
- Rendered visually via `:engine:animation` kinetic text engine with zero font or Unicode breakage.

## 7. Dependencies
- `:engine:ai` (Whisper.cpp / VAD)
- `:engine:audio` (`16kHz` mono resampler)
- `:engine:animation` (word-highlight text renderer)
- `:core:database`

## 8. Performance Considerations
- `16kHz` mono extraction takes `< 2s` for a 5-minute timeline.
- Inference runs via ARM64 NEON / dotprod optimization at faster-than-real-time speeds on modern Snapdragon/Dimensity SoCs with progress callbacks per audio chunk and low-memory unload on exit.

## 9. Testing Requirements
- **Unit Tests:** `.srt` and `.vtt` parser/serializer edge cases (UTF-8 BOM, multiline cues, millisecond comma/dot delimiters, overlap sanitization).
- **Instrumented Tests:** Transcribe reference English & Hindi audio clips offline; verify generated caption timestamps stay within clip boundaries and sync with audio peaks.

## 10. Completion Criteria
- [ ] Auto-Captions run 100% offline once language pack is downloaded.
- [ ] Word-level highlight animations export cleanly in sync with spoken audio.
- [ ] `.srt` and `.vtt` import/export round-trip without timestamp corruption.
