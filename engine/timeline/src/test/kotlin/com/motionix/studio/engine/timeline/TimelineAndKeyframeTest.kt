package com.motionix.studio.engine.timeline

import com.motionix.studio.core.projectmodel.AnimatableProperty
import com.motionix.studio.core.projectmodel.BezierHandles
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.ClipType
import com.motionix.studio.core.projectmodel.EasingType
import com.motionix.studio.core.projectmodel.Keyframe
import com.motionix.studio.core.projectmodel.KeyframeTrack
import com.motionix.studio.core.projectmodel.Project
import com.motionix.studio.core.projectmodel.SpeedConfig
import com.motionix.studio.core.projectmodel.SpeedPoint
import com.motionix.studio.core.projectmodel.Track
import com.motionix.studio.core.projectmodel.TrackType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TimelineAndKeyframeTest {

    private fun baseProject(): Project {
        val c1 = Clip(
            id = "c1",
            assetId = "a1",
            clipType = ClipType.VIDEO,
            name = "Clip 1",
            sourceInUs = 0L,
            sourceOutUs = 4_000_000L,
            timelineStartUs = 0L,
            timelineDurationUs = 4_000_000L,
            assetDurationUs = 8_000_000L,
            keyframeTracks = listOf(
                KeyframeTrack(
                    AnimatableProperty.POS_X,
                    listOf(
                        Keyframe("k1", 0L, 0f, EasingType.LINEAR),
                        Keyframe("k2", 4_000_000L, 100f, EasingType.LINEAR)
                    )
                )
            )
        )
        val c2 = Clip(
            id = "c2",
            assetId = "a2",
            clipType = ClipType.VIDEO,
            name = "Clip 2",
            sourceInUs = 0L,
            sourceOutUs = 3_000_000L,
            timelineStartUs = 4_000_000L,
            timelineDurationUs = 3_000_000L,
            assetDurationUs = 6_000_000L
        )
        return Project(
            id = "p1",
            title = "Test",
            tracks = listOf(Track("v1", "Main", TrackType.MAIN_VIDEO, clips = listOf(c1, c2)))
        )
    }

    @Test
    fun `splitClipAtPlayhead preserves total duration and keyframe midpoint continuity`() {
        val split = TimelineOperations.splitClipAtPlayhead(baseProject(), "c1", 2_000_000L)
        val clips = split.tracks.first().clips
        assertEquals(3, clips.size)
        assertEquals(2_000_000L, clips[0].timelineDurationUs)
        assertEquals(2_000_000L, clips[1].timelineDurationUs)
        assertEquals(2_000_000L, clips[1].timelineStartUs)
        assertEquals(7_000_000L, split.totalDurationUs)

        // Verify midpoint keyframe preserved smoothly on both halves
        val leftEndVal = KeyframeEvaluator.evaluateProperty(clips[0].keyframeTracks, AnimatableProperty.POS_X, 2_000_000L, -1f)
        val rightStartVal = KeyframeEvaluator.evaluateProperty(clips[1].keyframeTracks, AnimatableProperty.POS_X, 0L, -1f)
        assertEquals(50f, leftEndVal, 0.01f)
        assertEquals(50f, rightStartVal, 0.01f)
    }

    @Test
    fun `ripple delete shifts downstream clips cleanly and undo restores`() {
        val processor = TimelineCommandProcessor(baseProject())
        processor.applyEdit("Delete C1") { p -> TimelineOperations.deleteClip(p, "c1", ripple = true) }
        val after = processor.project.value
        assertEquals(1, after.tracks.first().clips.size)
        assertEquals(0L, after.tracks.first().clips.first().timelineStartUs)
        assertEquals(3_000_000L, after.totalDurationUs)

        assertTrue(processor.undo())
        assertEquals(7_000_000L, processor.project.value.totalDurationUs)
        assertTrue(processor.redo())
        assertEquals(3_000_000L, processor.project.value.totalDurationUs)
    }

    @Test
    fun `gesture transactionId coalesces slider edits into single undo step`() {
        val processor = TimelineCommandProcessor(baseProject())
        processor.applyEdit("Drag Opacity", transactionId = "tx-1") { p ->
            TimelineOperations.updateClip(p, "c1") { it.copy(opacity = 0.8f) }
        }
        processor.applyEdit("Drag Opacity", transactionId = "tx-1") { p ->
            TimelineOperations.updateClip(p, "c1") { it.copy(opacity = 0.5f) }
        }
        assertEquals(0.5f, processor.project.value.tracks.first().clips.first().opacity, 0.001f)
        assertTrue(processor.undo())
        assertEquals(1.0f, processor.project.value.tracks.first().clips.first().opacity, 0.001f)
        assertFalse(processor.canUndo)
    }

    @Test
    fun `slip and slide maintain clip invariants`() {
        val slipped = TimelineOperations.slipClip(baseProject(), "c1", 1_500_000L)
        val c1 = slipped.tracks.first().clips.first()
        assertEquals(1_500_000L, c1.sourceInUs)
        assertEquals(5_500_000L, c1.sourceOutUs)
        assertEquals(4_000_000L, c1.timelineDurationUs)

        // Add third clip to test Slide on middle clip
        val p3 = TimelineOperations.appendClip(
            baseProject(),
            "v1",
            Clip("c3", "a3", clipType = ClipType.VIDEO, name = "C3", timelineStartUs = 7_000_000L, timelineDurationUs = 3_000_000L, assetDurationUs = 5_000_000L)
        )
        val slid = TimelineOperations.slideClip(p3, "c2", 500_000L)
        assertEquals(10_000_000L, slid.totalDurationUs)
        assertEquals(4_500_000L, slid.tracks.first().clips[1].timelineStartUs)
        assertEquals(2_500_000L, slid.tracks.first().clips[2].timelineDurationUs)
    }

    @Test
    fun `cubic bezier solver stays monotonic and matches endpoints`() {
        val handles = BezierHandles(0.25f, 0.1f, 0.25f, 1.0f)
        assertEquals(0.0, KeyframeEvaluator.solveCubicBezier(0.0, 0.25, 0.1, 0.25, 1.0), 1e-6)
        assertEquals(1.0, KeyframeEvaluator.solveCubicBezier(1.0, 0.25, 0.1, 0.25, 1.0), 1e-6)
        var prev = 0.0
        for (i in 1..20) {
            val v = KeyframeEvaluator.easeValue(i / 20.0, EasingType.CUBIC_BEZIER, handles)
            assertTrue("Bezier decreased at $i: $v < $prev", v >= prev - 1e-6)
            prev = v
        }
    }

    @Test
    fun `speed ramp solver stays strictly monotonic across deceleration`() {
        val curve = SpeedConfig(
            curvePoints = listOf(
                SpeedPoint(0.0f, 4.0f),
                SpeedPoint(0.5f, 0.25f),
                SpeedPoint(1.0f, 2.0f)
            )
        )
        val totalTimelineDur = SpeedRampSolver.computeTimelineDurationUs(4_000_000L, curve)
        assertTrue(totalTimelineDur > 1_000_000L)
        var prevSource = -1L
        for (step in 0..40) {
            val t = (totalTimelineDur * step) / 40L
            val src = SpeedRampSolver.mapTimelineLocalToSourceOffsetUs(t, totalTimelineDur, 4_000_000L, curve)
            assertTrue("Non-monotonic speed map at step $step: $src < $prevSource", src >= prevSource)
            prevSource = src
        }
        assertEquals(4_000_000L, prevSource)
    }
}
