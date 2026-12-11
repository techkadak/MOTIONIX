# Feature Specification: AI Studio (Smart Tools & Generative Hub)

## 1. Feature Name
AI Studio (Smart Cut, Scene Detection, Auto-Reframe, AI Enhance & Optional Generative Workflows)

## 2. Purpose
Accelerate repetitive editing tasks and unlock modern AI-assisted creation workflows — prioritizing fast, private, offline on-device intelligence while cleanly supporting optional user-authorized generative tools.

## 3. Complete Functionality
- **AI Studio Hub + In-Editor Contextual Actions:**
  - *Smart Cut / Silence Remover:* Scans audio tracks with VAD to detect dead air, pauses, and filler gaps; previews cut intervals and applies ripple cleanup in one tap.
  - *Scene / Shot Cut Detection:* Analyzes video frames for abrupt cuts and splits long raw recordings into individual editable scenes automatically.
  - *Smart Auto-Reframe:* Converts horizontal `16:9` clips into vertical `9:16` / `1:1` / `4:5` while dynamically tracking the active speaker/subject with smooth damped pan keyframes.
  - *AI Video Enhance / Denoise / Upscale:* Sharpens soft footage, reduces low-light sensor noise, and enhances facial/edge detail within hardware thermal limits.
  - *AI Script / Storyboard & Generative Video Adapter:* Pluggable workflow interface for AI storyboard drafting, text-to-b-roll, or AI voiceover synthesis when the user explicitly opts in to a generative backend or local generator pack.
- **Offline Model Pack Manager:** Inspect downloaded model size, SHA-256 verification status, update or delete unused packs anytime.

## 4. User Interaction
- Open `AI Studio` from Dashboard or tap `AI` inside Editor Tool Dock.
- Preview live detection results (e.g., highlighted yellow silence regions on waveform before clicking `Apply Cut`, or bounding-box preview on Auto-Reframe) with full Undo support.

## 5. UI Requirements
- Clear **Offline Ready** badge vs **Network Consent Required** badge on every AI tool so creators always know what runs purely on-device vs online.
- Progress sheet with real-time percentage, ETA, thermal warning fallback, and safe Cancel button.

## 6. Technical Implementation
- Orchestrated by `:engine:ai` ([`ai-studio/ai-models-and-pipelines.md`](../ai-studio/ai-models-and-pipelines.md)) built atop **LiteRT (TFLite)** GPU/NNAPI delegates, **MediaPipe**, and native C++ DSP/VAD.
- Auto-Reframe outputs editable standard `posX`/`posY` keyframes on the clip rather than baking destructive crops, letting creators refine tracking manually afterward.

## 7. Dependencies
- `:engine:ai`
- `:engine:timeline` (scene split, ripple cut, auto-reframe keyframe injection)
- `:engine:media` & `:engine:audio`
- `:feature:aistudio`

## 8. Performance Considerations
- Heavy AI batch analyzers process sequentially on background worker threads with explicit memory ceilings (`<= 512 MB` native inference heap) and release TFLite `Interpreter` handles immediately on completion.
- Model downloads stream cleanly to temp files, verify SHA-256 checksums, and atomically move into `filesDir/packs/`.

## 9. Testing Requirements
- **Unit Tests:** Silence threshold interval merging, auto-reframe spline smoothing clamping inside canvas bounds, SHA-256 pack verification rejection on tampered files.
- **Instrumented Tests:** Run Auto-Reframe and Smart Cut on sample talking-head clip; verify smooth pan keyframes and accurate ripple trim timestamps.

## 10. Completion Criteria
- [ ] Smart Cut, Scene Detection, and Auto-Reframe run 100% offline with one-tap Undo support.
- [ ] Optional network generative tools enforce explicit user consent before transmitting any prompt or media.
