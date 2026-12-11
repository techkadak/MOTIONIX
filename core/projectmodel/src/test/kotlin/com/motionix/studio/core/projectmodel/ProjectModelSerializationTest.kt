package com.motionix.studio.core.projectmodel

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class ProjectModelSerializationTest {
    private val json = Json {
        prettyPrint = false
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    @Test
    fun `project roundtrip serialization preserves tracks clips keyframes and color grade`() {
        val clip = Clip(
            id = "clip-1",
            assetId = "asset-1",
            clipType = ClipType.VIDEO,
            name = "Intro Shot",
            sourceInUs = 0L,
            sourceOutUs = 5_000_000L,
            timelineStartUs = 0L,
            timelineDurationUs = 5_000_000L,
            assetDurationUs = 10_000_000L,
            blendMode = BlendMode.SCREEN,
            colorGrade = ColorGradeSpec(exposureEv = 0.4f, creativeLutId = "02_teal_orange.cube"),
            keyframeTracks = listOf(
                KeyframeTrack(
                    property = AnimatableProperty.OPACITY,
                    keyframes = listOf(
                        Keyframe("kf-1", 0L, 0f, EasingType.EASE_IN_OUT),
                        Keyframe("kf-2", 1_000_000L, 1f, EasingType.CUBIC_BEZIER)
                    )
                )
            )
        )
        val project = Project(
            id = "proj-1",
            title = "Cyberpunk Reel",
            settings = ProjectSettings(aspectRatio = AspectRatioPreset.PORTRAIT_9_16, fps = 60.0),
            assets = mapOf(
                "asset-1" to MediaAsset(
                    id = "asset-1",
                    uriString = "content://media/external/video/42",
                    displayName = "clip.mp4",
                    mediaType = MediaType.VIDEO,
                    durationUs = 10_000_000L,
                    width = 1920,
                    height = 1080,
                    fps = 60.0
                )
            ),
            tracks = listOf(
                Track(
                    id = "track-v1",
                    name = "Main Video",
                    type = TrackType.MAIN_VIDEO,
                    clips = listOf(clip)
                )
            )
        )

        val encoded = json.encodeToString(project)
        val decoded = json.decodeFromString<Project>(encoded)
        assertEquals(project, decoded)
        assertEquals(5_000_000L, decoded.totalDurationUs)
    }
}
