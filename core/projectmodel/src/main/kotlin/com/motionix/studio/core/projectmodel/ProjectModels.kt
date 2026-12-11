package com.motionix.studio.core.projectmodel

import kotlinx.serialization.Serializable

const val CURRENT_PROJECT_SCHEMA_VERSION = 1

@Serializable
enum class AspectRatioPreset(val label: String, val width: Int, val height: Int) {
    PORTRAIT_9_16("9:16", 1080, 1920),
    LANDSCAPE_16_9("16:9", 1920, 1080),
    SQUARE_1_1("1:1", 1080, 1080),
    PORTRAIT_4_5("4:5", 1080, 1350),
    PORTRAIT_3_4("3:4", 1080, 1440),
    LANDSCAPE_4_3("4:3", 1440, 1080),
    CINEMA_21_9("21:9", 2520, 1080),
    CUSTOM("Custom", 1920, 1080)
}

@Serializable
enum class PreviewQuality { LOW, MEDIUM, HIGH, AUTO }

@Serializable
enum class ProjectMode { VIDEO, PHOTO }

@Serializable
enum class MediaType { VIDEO, IMAGE, AUDIO, LUT, FONT, LOTTIE, SUBTITLE }

@Serializable
enum class TrackType {
    MAIN_VIDEO,
    OVERLAY_VIDEO,
    IMAGE,
    TEXT,
    SHAPE_STICKER,
    ADJUSTMENT,
    AUDIO_MUSIC,
    AUDIO_VOICEOVER,
    AUDIO_SFX,
    CAPTIONS
}

@Serializable
enum class ClipType {
    VIDEO,
    IMAGE,
    AUDIO,
    TEXT,
    SHAPE,
    STICKER,
    PARTICLE,
    ADJUSTMENT,
    CAPTION,
    COMPOUND
}

@Serializable
enum class FitMode { FIT, FILL, STRETCH, BLUR_FILL }

@Serializable
enum class BlendMode {
    NORMAL,
    MULTIPLY,
    SCREEN,
    OVERLAY,
    SOFT_LIGHT,
    HARD_LIGHT,
    ADD,
    DARKEN,
    LIGHTEN,
    DIFFERENCE,
    EXCLUSION
}

@Serializable
enum class EasingType {
    HOLD,
    LINEAR,
    EASE_IN,
    EASE_OUT,
    EASE_IN_OUT,
    CUBIC_BEZIER,
    SPRING
}

@Serializable
enum class AnimatableProperty {
    POS_X,
    POS_Y,
    SCALE_X,
    SCALE_Y,
    ROTATION_DEG,
    ANCHOR_X,
    ANCHOR_Y,
    OPACITY,
    BLUR_AMOUNT,
    BRIGHTNESS,
    CONTRAST,
    SATURATION,
    GLOW_INTENSITY,
    EFFECT_PARAM_0,
    EFFECT_PARAM_1,
    MASK_FEATHER,
    MASK_EXPANSION,
    AUDIO_VOLUME,
    AUDIO_PAN
}

@Serializable
enum class FrameInterpolationMode { NEAREST, FRAME_BLEND, OPTICAL_FLOW }

@Serializable
enum class MaskType { RECTANGLE, CIRCLE, LINEAR, RADIAL, STAR, POLYGON, BEZIER_PATH }

@Serializable
enum class TransitionAlignment { CENTER, START_AT_CUT, END_AT_CUT }

@Serializable
enum class TextAnimationKind {
    NONE,
    FADE,
    SLIDE_UP,
    SLIDE_DOWN,
    SLIDE_LEFT,
    SCALE_POP,
    BOUNCE,
    ROTATE_REVEAL,
    TYPEWRITER,
    CHARACTER_REVEAL,
    WORD_REVEAL,
    TRACKING_REVEAL,
    WAVE,
    PULSE,
    GLITCH
}

@Serializable
enum class VectorShapeKind { RECTANGLE, ROUNDED_RECT, CIRCLE, TRIANGLE, STAR, POLYGON, LINE, ARROW }

@Serializable
enum class ParticleKind { SNOW, EMBERS, CONFETTI, BOKEH, RAIN, SPARKS, SPEED_LINES }

@Serializable
data class ProjectSettings(
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16,
    val width: Int = 1080,
    val height: Int = 1920,
    val fps: Double = 30.0,
    val audioSampleRateHz: Int = 48_000,
    val backgroundColorArgb: Long = 0xFF000000L,
    val colorSpace: String = "Rec.709",
    val previewQuality: PreviewQuality = PreviewQuality.AUTO,
    val snappingEnabled: Boolean = true,
    val rippleModeEnabled: Boolean = true
)

@Serializable
data class MediaAsset(
    val id: String,
    val uriString: String,
    val displayName: String,
    val mediaType: MediaType,
    val mimeType: String = "",
    val durationUs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val fps: Double = 0.0,
    val rotationDeg: Int = 0,
    val audioChannels: Int = 0,
    val sampleRateHz: Int = 48_000,
    val fileSizeBytes: Long = 0L,
    val proxyPath: String? = null,
    val waveformPeakPath: String? = null,
    val thumbnailSpritePath: String? = null,
    val isMissing: Boolean = false,
    val isFavorite: Boolean = false
)

@Serializable
data class Transform2D(
    val posX: Float = 0f,
    val posY: Float = 0f,
    val scaleX: Float = 1f,
    val scaleY: Float = 1f,
    val uniformScaleLocked: Boolean = true,
    val rotationDeg: Float = 0f,
    val anchorX: Float = 0.5f,
    val anchorY: Float = 0.5f,
    val flipH: Boolean = false,
    val flipV: Boolean = false
)

@Serializable
data class CropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
)

@Serializable
data class SpeedPoint(
    val normalizedTime: Float,
    val speedMultiplier: Float
)

@Serializable
data class SpeedConfig(
    val constantSpeed: Float = 1f,
    val preservePitch: Boolean = true,
    val interpolationMode: FrameInterpolationMode = FrameInterpolationMode.NEAREST,
    val curvePoints: List<SpeedPoint> = emptyList()
)

@Serializable
data class BezierHandles(
    val x1: Float = 0.42f,
    val y1: Float = 0f,
    val x2: Float = 0.58f,
    val y2: Float = 1f
)

@Serializable
data class Keyframe(
    val id: String,
    val localTimeUs: Long,
    val value: Float,
    val easing: EasingType = EasingType.LINEAR,
    val bezierHandles: BezierHandles = BezierHandles()
)

@Serializable
data class KeyframeTrack(
    val property: AnimatableProperty,
    val keyframes: List<Keyframe> = emptyList()
)

@Serializable
data class MotionPathPoint(
    val x: Float,
    val y: Float,
    val inHandleX: Float = 0f,
    val inHandleY: Float = 0f,
    val outHandleX: Float = 0f,
    val outHandleY: Float = 0f
)

@Serializable
data class EffectInstance(
    val id: String,
    val effectId: String,
    val name: String,
    val enabled: Boolean = true,
    val intensity: Float = 1f,
    val params: Map<String, Float> = emptyMap(),
    val version: Int = 1
)

@Serializable
data class TransitionInstance(
    val id: String,
    val transitionId: String,
    val name: String,
    val durationUs: Long = 500_000L,
    val alignment: TransitionAlignment = TransitionAlignment.CENTER,
    val easing: EasingType = EasingType.EASE_IN_OUT,
    val intensity: Float = 1f,
    val directionDeg: Float = 0f,
    val audioCrossfadeEqualPower: Boolean = true
)

@Serializable
data class ColorWheelOffset(
    val r: Float = 0f,
    val g: Float = 0f,
    val b: Float = 0f,
    val luma: Float = 0f
)

@Serializable
data class CurvePoint(val x: Float, val y: Float)

@Serializable
data class HslBandAdjust(
    val hueShift: Float = 0f,
    val saturation: Float = 0f,
    val luminance: Float = 0f
)

@Serializable
data class ColorGradeSpec(
    val exposureEv: Float = 0f,
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val highlights: Float = 0f,
    val shadows: Float = 0f,
    val whites: Float = 0f,
    val blacks: Float = 0f,
    val gamma: Float = 0f,
    val temperature: Float = 0f,
    val tint: Float = 0f,
    val saturation: Float = 0f,
    val vibrance: Float = 0f,
    val vignette: Float = 0f,
    val sharpen: Float = 0f,
    val grain: Float = 0f,
    val fade: Float = 0f,
    val lift: ColorWheelOffset = ColorWheelOffset(),
    val gammaWheel: ColorWheelOffset = ColorWheelOffset(),
    val gain: ColorWheelOffset = ColorWheelOffset(),
    val lumaCurve: List<CurvePoint> = listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f)),
    val redCurve: List<CurvePoint> = listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f)),
    val greenCurve: List<CurvePoint> = listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f)),
    val blueCurve: List<CurvePoint> = listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f)),
    val hslBands: Map<String, HslBandAdjust> = emptyMap(),
    val inputLutId: String? = null,
    val inputLutIntensity: Float = 1f,
    val creativeLutId: String? = null,
    val creativeLutIntensity: Float = 0.8f
)

@Serializable
data class MaskPoint(val x: Float, val y: Float)

@Serializable
data class MaskShape(
    val id: String,
    val type: MaskType,
    val centerX: Float = 0.5f,
    val centerY: Float = 0.5f,
    val width: Float = 0.6f,
    val height: Float = 0.6f,
    val rotationDeg: Float = 0f,
    val cornerRadius: Float = 0.05f,
    val feather: Float = 0.05f,
    val expansion: Float = 0f,
    val inverted: Boolean = false,
    val opacity: Float = 1f,
    val points: List<MaskPoint> = emptyList(),
    val effectOnly: Boolean = false
)

@Serializable
data class ChromaKeySpec(
    val enabled: Boolean = false,
    val keyColorArgb: Long = 0xFF00B140L,
    val similarity: Float = 0.25f,
    val smoothness: Float = 0.12f,
    val spillSuppression: Float = 0.55f,
    val shadowPreservation: Float = 0.2f
)

@Serializable
data class AudioEqBand(
    val frequencyHz: Float,
    val gainDb: Float = 0f,
    val q: Float = 1.0f
)

@Serializable
data class CompressorSpec(
    val enabled: Boolean = false,
    val thresholdDb: Float = -18f,
    val ratio: Float = 3.0f,
    val attackMs: Float = 12f,
    val releaseMs: Float = 120f,
    val makeupGainDb: Float = 2f
)

@Serializable
data class AudioAutomation(
    val eqBands: List<AudioEqBand> = listOf(
        AudioEqBand(80f), AudioEqBand(250f), AudioEqBand(1000f), AudioEqBand(4000f), AudioEqBand(12000f)
    ),
    val compressor: CompressorSpec = CompressorSpec(),
    val reverbMix: Float = 0f,
    val delayMix: Float = 0f,
    val delayTimeMs: Float = 240f,
    val noiseReduction: Float = 0f,
    val duckingTarget: Boolean = false,
    val duckingTrigger: Boolean = false,
    val duckingAmountDb: Float = -10f
)

@Serializable
data class ClipAudioSpec(
    val volume: Float = 1f,
    val pan: Float = 0f,
    val muted: Boolean = false,
    val fadeInUs: Long = 0L,
    val fadeOutUs: Long = 0L,
    val pitchSemitones: Float = 0f,
    val automation: AudioAutomation = AudioAutomation()
)

@Serializable
data class TextLayerSpec(
    val text: String = "MOTIONIX",
    val fontAssetName: String = "Inter-Regular.ttf",
    val fontSizeSp: Float = 44f,
    val isBold: Boolean = true,
    val isItalic: Boolean = false,
    val letterSpacing: Float = 0.02f,
    val lineHeightMultiplier: Float = 1.15f,
    val alignment: Int = 0, // -1 left, 0 center, 1 right
    val colorArgb: Long = 0xFFFFFFFFL,
    val gradientEndColorArgb: Long? = null,
    val strokeColorArgb: Long = 0xFF000000L,
    val strokeWidthPx: Float = 4f,
    val shadowColorArgb: Long = 0xAA000000L,
    val shadowRadiusPx: Float = 8f,
    val shadowOffsetX: Float = 3f,
    val shadowOffsetY: Float = 4f,
    val backgroundColorArgb: Long? = null,
    val backgroundCornerRadius: Float = 16f,
    val glowRadius: Float = 0f,
    val curveAngleDeg: Float = 0f,
    val inAnimation: TextAnimationKind = TextAnimationKind.FADE,
    val outAnimation: TextAnimationKind = TextAnimationKind.NONE,
    val loopAnimation: TextAnimationKind = TextAnimationKind.NONE,
    val inDurationUs: Long = 450_000L,
    val outDurationUs: Long = 350_000L
)

@Serializable
data class VectorShapeSpec(
    val kind: VectorShapeKind = VectorShapeKind.ROUNDED_RECT,
    val fillColorArgb: Long = 0xFF4F8CFFL,
    val gradientEndColorArgb: Long? = null,
    val strokeColorArgb: Long = 0xFFFFFFFFL,
    val strokeWidthPx: Float = 0f,
    val cornerRadius: Float = 0.12f,
    val widthNorm: Float = 0.35f,
    val heightNorm: Float = 0.2f
)

@Serializable
data class ParticleEffectSpec(
    val kind: ParticleKind = ParticleKind.CONFETTI,
    val density: Float = 0.5f,
    val speed: Float = 1.0f,
    val wind: Float = 0f,
    val size: Float = 1.0f
)

@Serializable
data class Clip(
    val id: String,
    val assetId: String? = null,
    val sourceUriSnapshot: String? = null,
    val clipType: ClipType,
    val name: String,
    val sourceInUs: Long = 0L,
    val sourceOutUs: Long = 3_000_000L,
    val timelineStartUs: Long = 0L,
    val timelineDurationUs: Long = 3_000_000L,
    val assetDurationUs: Long = 3_000_000L,
    val transform: Transform2D = Transform2D(),
    val crop: CropRect = CropRect(),
    val fitMode: FitMode = FitMode.FIT,
    val opacity: Float = 1f,
    val blendMode: BlendMode = BlendMode.NORMAL,
    val isReversed: Boolean = false,
    val freezeFrameAtSourceUs: Long? = null,
    val speedConfig: SpeedConfig = SpeedConfig(),
    val effects: List<EffectInstance> = emptyList(),
    val colorGrade: ColorGradeSpec = ColorGradeSpec(),
    val masks: List<MaskShape> = emptyList(),
    val chromaKey: ChromaKeySpec? = null,
    val keyframeTracks: List<KeyframeTrack> = emptyList(),
    val motionPath: List<MotionPathPoint> = emptyList(),
    val orientAlongPath: Boolean = false,
    val transitionIn: TransitionInstance? = null,
    val transitionOut: TransitionInstance? = null,
    val audioSpec: ClipAudioSpec = ClipAudioSpec(),
    val textSpec: TextLayerSpec? = null,
    val shapeSpec: VectorShapeSpec? = null,
    val particleSpec: ParticleEffectSpec? = null,
    val parentClipId: String? = null,
    val groupId: String? = null,
    val compoundClips: List<Clip> = emptyList(),
    val isAudioLinked: Boolean = true,
    val isLocked: Boolean = false,
    val version: Int = 1
)

@Serializable
data class Track(
    val id: String,
    val name: String,
    val type: TrackType,
    val zIndex: Int = 0,
    val colorLabelArgb: Long = 0xFF2E4A7DL,
    val isMuted: Boolean = false,
    val isSolo: Boolean = false,
    val isLocked: Boolean = false,
    val isVisible: Boolean = true,
    val heightScale: Float = 1f,
    val volume: Float = 1f,
    val clips: List<Clip> = emptyList()
)

@Serializable
data class Marker(
    val id: String,
    val timeUs: Long,
    val label: String = "",
    val colorArgb: Long = 0xFF22D3EEL,
    val isBeatMarker: Boolean = false
)

@Serializable
data class WordTiming(
    val word: String,
    val startUs: Long,
    val endUs: Long
)

@Serializable
data class CaptionCue(
    val id: String,
    val startUs: Long,
    val endUs: Long,
    val text: String,
    val speakerLabel: String? = null,
    val words: List<WordTiming> = emptyList(),
    val stylePresetId: String = "bold_pop"
)

@Serializable
data class ExportPreset(
    val id: String = "default_1080p",
    val name: String = "1080p HD Balanced",
    val width: Int = 1920,
    val height: Int = 1080,
    val fps: Int = 30,
    val codecMime: String = "video/avc",
    val videoBitrateBps: Int = 16_000_000,
    val audioBitrateBps: Int = 192_000,
    val container: String = "mp4",
    val rangeStartUs: Long? = null,
    val rangeEndUs: Long? = null
)

@Serializable
data class TemplatePlaceholderSlot(
    val slotId: String,
    val label: String,
    val expectedType: MediaType,
    val requiredDurationUs: Long,
    val targetClipId: String
)

@Serializable
data class TemplateSchema(
    val id: String,
    val title: String,
    val category: String,
    val author: String = "MOTIONIX",
    val license: String = "Apache-2.0",
    val slots: List<TemplatePlaceholderSlot> = emptyList(),
    val project: Project
)

@Serializable
data class MotionixPackageManifest(
    val schemaVersion: Int = CURRENT_PROJECT_SCHEMA_VERSION,
    val projectId: String,
    val projectTitle: String,
    val createdEpochMs: Long,
    val includeMedia: Boolean,
    val assetChecksums: Map<String, String> = emptyMap()
)

@Serializable
data class Project(
    val id: String,
    val title: String,
    val mode: ProjectMode = ProjectMode.VIDEO,
    val schemaVersion: Int = CURRENT_PROJECT_SCHEMA_VERSION,
    val settings: ProjectSettings = ProjectSettings(),
    val assets: Map<String, MediaAsset> = emptyMap(),
    val tracks: List<Track> = emptyList(),
    val markers: List<Marker> = emptyList(),
    val captions: List<CaptionCue> = emptyList(),
    val thumbnailPath: String? = null,
    val createdAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val totalDurationUs: Long
        get() = tracks.flatMap { it.clips }.maxOfOrNull { it.timelineStartUs + it.timelineDurationUs } ?: 0L
}
