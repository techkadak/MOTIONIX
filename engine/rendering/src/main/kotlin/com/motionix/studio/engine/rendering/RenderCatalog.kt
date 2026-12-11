package com.motionix.studio.engine.rendering

import com.motionix.studio.core.projectmodel.ColorGradeSpec

data class EffectMetadata(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val defaultParams: Map<String, Float> = emptyMap(),
    val isHeavyGpu: Boolean = false
)

data class TransitionMetadata(
    val id: String,
    val name: String,
    val category: String,
    val defaultDirectionDeg: Float = 0f
)

data class CinematicLookPreset(
    val id: String,
    val name: String,
    val grade: ColorGradeSpec
)

object RenderCatalog {
    val effects: List<EffectMetadata> = listOf(
        EffectMetadata("gaussian_blur", "Gaussian Blur", "Blur & Focus", "Smooth spatial defocus blur", mapOf("radius" to 0.35f), true),
        EffectMetadata("radial_blur", "Radial Zoom Blur", "Blur & Focus", "Center-outward speed zoom blur", mapOf("radius" to 0.4f), true),
        EffectMetadata("motion_blur", "Directional Blur", "Blur & Focus", "Directional motion streak blur", mapOf("radius" to 0.4f, "angle" to 0f), true),
        EffectMetadata("tilt_shift", "Tilt-Shift Focus", "Blur & Focus", "Miniature selective horizontal focus band", mapOf("radius" to 0.45f, "band" to 0.5f), true),
        EffectMetadata("bloom_glow", "Bloom Glow", "Glow & Light", "Highlight threshold soft bloom", mapOf("threshold" to 0.65f, "amount" to 0.55f), true),
        EffectMetadata("halation", "Film Halation", "Glow & Light", "Analog red-amber highlight bleed", mapOf("amount" to 0.5f)),
        EffectMetadata("light_sweep", "Light Sweep", "Glow & Light", "Animated diagonal specular beam", mapOf("speed" to 1.0f, "width" to 0.25f)),
        EffectMetadata("chromatic_aberration", "Chromatic Split", "Distortion", "Optical RGB radial dispersion", mapOf("amount" to 0.4f)),
        EffectMetadata("wave_ripple", "Wave Ripple", "Distortion", "Fluid sinusoidal UV warp", mapOf("freq" to 0.5f, "amp" to 0.35f)),
        EffectMetadata("bulge_pinch", "Bulge / Lens", "Distortion", "Center fisheye magnification", mapOf("amount" to 0.4f)),
        EffectMetadata("pixelate", "Pixel Mosaic", "Stylize", "Retro mosaic pixel grid", mapOf("size" to 0.3f)),
        EffectMetadata("edge_sketch", "Ink Sketch", "Stylize", "Sobel edge contour drawing", mapOf("strength" to 0.7f)),
        EffectMetadata("halftone", "Comic Halftone", "Stylize", "Printed dot screen raster", mapOf("scale" to 0.4f)),
        EffectMetadata("duotone", "Duotone", "Stylize", "Two-tone cinema contrast mapping", mapOf("mix" to 0.8f)),
        EffectMetadata("glitch_rgb", "Glitch Slice", "Glitch & Retro", "Digital block shift & RGB tear", mapOf("amount" to 0.5f)),
        EffectMetadata("vhs_retro", "VHS Tape 94", "Glitch & Retro", "Tracking noise, scanlines & chroma bleed", mapOf("amount" to 0.55f)),
        EffectMetadata("scanlines", "CRT Scanlines", "Glitch & Retro", "Broadcast CRT phosphor lines", mapOf("density" to 0.5f)),
        EffectMetadata("camera_shake", "Handheld Shake", "Motion", "Organic deterministic camera shake", mapOf("amount" to 0.35f, "freq" to 0.5f)),
        EffectMetadata("kaleidoscope", "Kaleidoscope", "Motion", "Mirrored geometric prism symmetry", mapOf("segments" to 0.5f))
    )

    val transitions: List<TransitionMetadata> = listOf(
        TransitionMetadata("dissolve", "Cross Dissolve", "Basic"),
        TransitionMetadata("dip_black", "Dip to Black", "Basic"),
        TransitionMetadata("dip_white", "Dip to White", "Basic"),
        TransitionMetadata("flash_cut", "Additive Flash", "Light"),
        TransitionMetadata("push_left", "Push Left", "Slide & Push", 180f),
        TransitionMetadata("push_right", "Push Right", "Slide & Push", 0f),
        TransitionMetadata("push_up", "Push Up", "Slide & Push", 90f),
        TransitionMetadata("wipe_linear", "Linear Wipe", "Wipe", 0f),
        TransitionMetadata("iris_circle", "Iris Circle", "Geometric"),
        TransitionMetadata("split_barn", "Split Door", "Geometric"),
        TransitionMetadata("zoom_in", "Zoom Blur In", "Zoom & Spin"),
        TransitionMetadata("spin_swirl", "Spin Swirl", "Zoom & Spin"),
        TransitionMetadata("whip_pan", "Whip Pan", "Zoom & Spin", 0f),
        TransitionMetadata("glitch_cut", "Glitch Cut", "VFX"),
        TransitionMetadata("rgb_split_cut", "RGB Split Cut", "VFX"),
        TransitionMetadata("light_leak_burn", "Light Leak Burn", "Light")
    )

    val cinematicLooks: List<CinematicLookPreset> = listOf(
        CinematicLookPreset("neutral", "Neutral Clean", ColorGradeSpec()),
        CinematicLookPreset("warm_cinema", "Warm Cinema", ColorGradeSpec(contrast = 0.14f, temperature = 0.18f, saturation = 0.08f, creativeLutId = "03_warm_cinema.cube", creativeLutIntensity = 0.7f)),
        CinematicLookPreset("cool_night", "Cool Night", ColorGradeSpec(contrast = 0.18f, temperature = -0.22f, shadows = -0.1f, creativeLutId = "04_cool_night.cube", creativeLutIntensity = 0.75f)),
        CinematicLookPreset("teal_orange", "Teal & Orange", ColorGradeSpec(contrast = 0.16f, vibrance = 0.2f, creativeLutId = "02_teal_orange.cube", creativeLutIntensity = 0.85f)),
        CinematicLookPreset("soft_vintage", "Soft Vintage", ColorGradeSpec(fade = 0.25f, grain = 0.28f, vignette = 0.25f, creativeLutId = "07_vintage_matte.cube", creativeLutIntensity = 0.8f)),
        CinematicLookPreset("high_mono", "Noir Mono", ColorGradeSpec(saturation = -1.0f, contrast = 0.32f, vignette = 0.35f, grain = 0.2f)),
        CinematicLookPreset("golden_hour", "Golden Hour", ColorGradeSpec(exposureEv = 0.15f, temperature = 0.28f, highlights = -0.15f, creativeLutId = "06_golden_hour.cube", creativeLutIntensity = 0.8f)),
        CinematicLookPreset("cyber_neon", "Cyber Neon", ColorGradeSpec(contrast = 0.24f, vibrance = 0.3f, creativeLutId = "08_cyber_neon.cube", creativeLutIntensity = 0.85f)),
        CinematicLookPreset("bleach", "Bleach Bypass", ColorGradeSpec(saturation = -0.42f, contrast = 0.38f, creativeLutId = "05_bleach_bypass.cube", creativeLutIntensity = 0.75f)),
        CinematicLookPreset("emerald", "Emerald Forest", ColorGradeSpec(contrast = 0.12f, creativeLutId = "10_emerald_forest.cube", creativeLutIntensity = 0.8f))
    )

    val motionPresets: List<String> = listOf(
        "Smooth Zoom In",
        "Smooth Zoom Out",
        "Pop / Bounce",
        "Slide & Drift",
        "Rotation Reveal",
        "Overshoot & Settle",
        "Elastic Entrance",
        "Parallax Drift",
        "Camera Shake",
        "Whip Entrance",
        "Looping Pulse",
        "Floating Motion"
    )
}
