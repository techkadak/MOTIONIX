# Screen Flows & Studio Workspace Wireframes

## 1. Application Navigation Graph

```mermaid
flowchart TD
    Launch["Launch / Splash (Warm Render Pool)"] --> Dashboard["Project Dashboard"]
    Dashboard --> MediaPicker["Media Picker (Video / Photo / Audio)"]
    Dashboard --> Templates["Templates & Presets Browser"]
    Dashboard --> PhotoEditor["Photo & Thumbnail Editor"]
    Dashboard --> AIHub["AI Studio Hub"]
    Dashboard --> Settings["Settings, Themes & Auth"]
    MediaPicker --> Editor["Studio Video Editor Workspace"]
    Templates --> Editor
    Dashboard -->|Open Existing Project| Editor
    Editor --> ColorScopes["Color Grading & Live Scopes Panel"]
    Editor --> KeyframeGraph["Keyframe Bezier Curve Editor"]
    Editor --> AudioMixer["Multitrack Audio Mixer & DSP"]
    Editor --> AIModal["In-Editor AI Tools (Captions / Matting / Reframe)"]
    Editor --> ExportSheet["Export Configuration & 4K Prober"]
    ExportSheet --> ExportProgress["Foreground Export Progress"]
```

---

## 2. Studio Editor Workspace Layout (Portrait & Landscape Adaptive)

```text
+-------------------------------------------------------+
| [< Back]  Project Name [4K 60]   [Undo][Redo] [Export]|  <- Top Studio Bar (48dp)
+-------------------------------------------------------+
|                                                       |
|                 [ Safe-Area Guides ]                  |
|               REAL-TIME GPU PREVIEW                   |  <- SurfaceView (GLES/Vulkan)
|                 (Pinch/Drag/Rotate)                   |     ~42% Portrait / Left 60% Tablet
|                                                       |
+-------------------------------------------------------+
|  00:12.14 / 01:05.00   [|<]  [>]  [>|]   [FS] [Snap]  |  <- Transport & Timecode Bar
+-------------------------------------------------------+
|  [Add] | V2  [ Text / Overlay / Sticker            ]  |
|  [Eye] | V1  [==== Clip 1 ====][T][==== Clip 2 ====]  |  <- Custom Compose Canvas
|  [Vol] | A1  [~~~ Voiceover Waveform ~~~~~~~~~~~~~~]  |     Multitrack Timeline
|  [M]   | A2  [~~~ Background Music (Ducked) ~~~~~~~]  |     (Centered Playhead |)
+-------------------------------------------------------+
| [Edit] [Audio] [Text] [FX] [Color] [Mask] [AI] [Anim] |  <- Contextual Bottom Tool Dock
+-------------------------------------------------------+
```

### Adaptive Tablet / Foldable / Landscape Layout
On screens with `WindowWidthSizeClass.Expanded` or landscape orientation:
- Preview monitor occupies top-left; active inspector (Color Wheels, Scopes, Bezier Curve Graph, Effect Sliders) docks cleanly on the right side without occluding the video monitor.
- Multitrack timeline spans full bottom width for maximum multi-layer visibility.
