package com.motionix.studio.engine.timeline

import com.motionix.studio.core.common.TimeFormatters
import com.motionix.studio.core.projectmodel.AnimatableProperty
import com.motionix.studio.core.projectmodel.BlendMode
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.ClipType
import com.motionix.studio.core.projectmodel.ColorGradeSpec
import com.motionix.studio.core.projectmodel.EffectInstance
import com.motionix.studio.core.projectmodel.Keyframe
import com.motionix.studio.core.projectmodel.KeyframeTrack
import com.motionix.studio.core.projectmodel.Marker
import com.motionix.studio.core.projectmodel.MaskShape
import com.motionix.studio.core.projectmodel.Project
import com.motionix.studio.core.projectmodel.SpeedConfig
import com.motionix.studio.core.projectmodel.Track
import com.motionix.studio.core.projectmodel.TrackType
import com.motionix.studio.core.projectmodel.Transform2D
import com.motionix.studio.core.projectmodel.TransitionInstance
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID
import kotlin.math.abs

data class TimelineRevisionEntry(
    val label: String,
    val transactionId: String?,
    val project: Project
)

data class EvaluatedClipFrame(
    val clip: Clip,
    val track: Track,
    val sourcePtsUs: Long,
    val normalizedProgress: Float,
    val evaluatedValues: Map<AnimatableProperty, Float>,
    val activeTransitionOut: TransitionInstance? = null,
    val transitionProgress: Float = 0f
)

data class RenderFramePlan(
    val playheadUs: Long,
    val canvasWidth: Int,
    val canvasHeight: Int,
    val activeLayers: List<EvaluatedClipFrame>
)

/**
 * Immutable timeline command processor with 120-step Undo/Redo, gesture coalescing,
 * ripple/non-ripple editing, split/trim/slip/slide, and deterministic frame plan evaluation.
 */
class TimelineCommandProcessor(
    initialProject: Project,
    private val maxHistorySteps: Int = 120
) {
    private val _project = MutableStateFlow(initialProject)
    val project: StateFlow<Project> = _project.asStateFlow()

    private val undoStack = ArrayDeque<TimelineRevisionEntry>()
    private val redoStack = ArrayDeque<TimelineRevisionEntry>()

    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    fun loadProject(newProject: Project) {
        undoStack.clear()
        redoStack.clear()
        _project.value = newProject
    }

    fun applyEdit(
        label: String,
        transactionId: String? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
        transform: (Project) -> Project
    ): Project {
        val current = _project.value
        val updated = transform(current).copy(updatedAtEpochMs = nowEpochMs)
        if (updated == current) return current

        val lastUndo = undoStack.lastOrNull()
        val coalesced = transactionId != null && lastUndo?.transactionId == transactionId
        if (!coalesced) {
            undoStack.addLast(TimelineRevisionEntry(label, transactionId, current))
            if (undoStack.size > maxHistorySteps) {
                undoStack.removeFirst()
            }
        }
        redoStack.clear()
        _project.value = updated
        return updated
    }

    fun undo(): Boolean {
        val prev = undoStack.removeLastOrNull() ?: return false
        redoStack.addLast(TimelineRevisionEntry(prev.label, null, _project.value))
        _project.value = prev.project
        return true
    }

    fun redo(): Boolean {
        val next = redoStack.removeLastOrNull() ?: return false
        undoStack.addLast(TimelineRevisionEntry(next.label, null, _project.value))
        _project.value = next.project
        return true
    }
}

object TimelineOperations {
    const val MIN_CLIP_DURATION_US = 100_000L // 100ms minimum

    fun addTrack(project: Project, type: TrackType, name: String): Project {
        val maxZ = project.tracks.maxOfOrNull { it.zIndex } ?: -1
        val color = when (type) {
            TrackType.MAIN_VIDEO -> 0xFF2E4A7DL
            TrackType.OVERLAY_VIDEO, TrackType.IMAGE -> 0xFF5B3B8CL
            TrackType.TEXT, TrackType.CAPTIONS -> 0xFF9A5A1EL
            TrackType.SHAPE_STICKER -> 0xFF7C3AEDL
            TrackType.ADJUSTMENT -> 0xFF83385AL
            TrackType.AUDIO_MUSIC, TrackType.AUDIO_VOICEOVER, TrackType.AUDIO_SFX -> 0xFF1E6B52L
        }
        val track = Track(
            id = "track_${UUID.randomUUID().toString().take(8)}",
            name = name,
            type = type,
            zIndex = maxZ + 1,
            colorLabelArgb = color
        )
        return project.copy(tracks = project.tracks + track)
    }

    fun appendClip(project: Project, trackId: String, clip: Clip): Project {
        val track = project.tracks.firstOrNull { it.id == trackId } ?: return project
        val startUs = if (track.type == TrackType.MAIN_VIDEO) {
            track.clips.maxOfOrNull { it.timelineStartUs + it.timelineDurationUs } ?: 0L
        } else {
            clip.timelineStartUs
        }
        val normalizedClip = clip.copy(timelineStartUs = startUs.coerceAtLeast(0L))
        return updateTrack(project, trackId) { t ->
            t.copy(clips = (t.clips + normalizedClip).sortedBy { it.timelineStartUs })
        }
    }

    fun splitClipAtPlayhead(project: Project, clipId: String, playheadUs: Long): Project {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val clip = track.clips.first { it.id == clipId }
        if (clip.isLocked) return project

        val localSplit = playheadUs - clip.timelineStartUs
        if (localSplit <= MIN_CLIP_DURATION_US || (clip.timelineDurationUs - localSplit) <= MIN_CLIP_DURATION_US) {
            return project
        }

        val sourceSpan = (clip.sourceOutUs - clip.sourceInUs).coerceAtLeast(1L)
        val splitSourceOffset = SpeedRampSolver.mapTimelineLocalToSourceOffsetUs(
            timelineLocalUs = localSplit,
            timelineDurationUs = clip.timelineDurationUs,
            sourceSpanUs = sourceSpan,
            speedConfig = clip.speedConfig
        )
        val splitSourceUs = if (clip.isReversed) {
            (clip.sourceOutUs - splitSourceOffset).coerceIn(clip.sourceInUs, clip.sourceOutUs)
        } else {
            (clip.sourceInUs + splitSourceOffset).coerceIn(clip.sourceInUs, clip.sourceOutUs)
        }

        val (leftKfs, rightKfs) = KeyframeEvaluator.splitKeyframeTracks(clip.keyframeTracks, localSplit)

        val leftClip = clip.copy(
            sourceOutUs = if (clip.isReversed) clip.sourceOutUs else splitSourceUs,
            sourceInUs = if (clip.isReversed) splitSourceUs else clip.sourceInUs,
            timelineDurationUs = localSplit,
            keyframeTracks = leftKfs,
            transitionOut = null
        )
        val rightClip = clip.copy(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            timelineStartUs = playheadUs,
            timelineDurationUs = clip.timelineDurationUs - localSplit,
            sourceInUs = if (clip.isReversed) clip.sourceInUs else splitSourceUs,
            sourceOutUs = if (clip.isReversed) splitSourceUs else clip.sourceOutUs,
            keyframeTracks = rightKfs,
            transitionIn = null
        )

        return updateTrack(project, track.id) { t ->
            val updated = t.clips.flatMap { if (it.id == clipId) listOf(leftClip, rightClip) else listOf(it) }
            t.copy(clips = updated.sortedBy { it.timelineStartUs })
        }
    }

    fun deleteClip(project: Project, clipId: String, ripple: Boolean): Project {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val target = track.clips.first { it.id == clipId }
        if (target.isLocked) return project

        val shiftDelta = target.timelineDurationUs
        val cutEndUs = target.timelineStartUs + shiftDelta

        val newTracks = project.tracks.map { t ->
            if (t.id == track.id) {
                val remaining = t.clips.filterNot { it.id == clipId }.map { c ->
                    if (ripple && t.type == TrackType.MAIN_VIDEO && c.timelineStartUs >= cutEndUs) {
                        c.copy(timelineStartUs = (c.timelineStartUs - shiftDelta).coerceAtLeast(0L))
                    } else c
                }
                t.copy(clips = remaining)
            } else if (ripple && track.type == TrackType.MAIN_VIDEO && project.settings.rippleModeEnabled) {
                t.copy(
                    clips = t.clips.map { c ->
                        if (c.timelineStartUs >= cutEndUs && !c.isLocked && !t.isLocked) {
                            c.copy(timelineStartUs = (c.timelineStartUs - shiftDelta).coerceAtLeast(0L))
                        } else c
                    }
                )
            } else {
                t
            }
        }
        return project.copy(tracks = newTracks)
    }

    fun trimClip(
        project: Project,
        clipId: String,
        newTimelineStartUs: Long?,
        newTimelineDurationUs: Long?,
        ripple: Boolean
    ): Project {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (track.isLocked) return project
        val clip = track.clips.first { it.id == clipId }
        if (clip.isLocked) return project

        val targetStart = (newTimelineStartUs ?: clip.timelineStartUs).coerceAtLeast(0L)
        val deltaStart = targetStart - clip.timelineStartUs
        val maxAvailTail = if (clip.clipType == ClipType.VIDEO || clip.clipType == ClipType.AUDIO) {
            ((clip.assetDurationUs - clip.sourceInUs) / clip.speedConfig.constantSpeed.coerceAtLeast(0.1f)).toLong()
        } else {
            Long.MAX_VALUE / 2
        }

        val targetDur = (newTimelineDurationUs ?: (clip.timelineDurationUs - deltaStart))
            .coerceIn(MIN_CLIP_DURATION_US, maxAvailTail.coerceAtLeast(MIN_CLIP_DURATION_US))
        val newSourceIn = (clip.sourceInUs + (deltaStart * clip.speedConfig.constantSpeed).toLong())
            .coerceIn(0L, (clip.assetDurationUs - MIN_CLIP_DURATION_US).coerceAtLeast(0L))
        val newSourceOut = (newSourceIn + (targetDur * clip.speedConfig.constantSpeed).toLong())
            .coerceIn(newSourceIn + 1L, clip.assetDurationUs.coerceAtLeast(newSourceIn + 1L))

        val endDelta = (targetStart + targetDur) - (clip.timelineStartUs + clip.timelineDurationUs)
        val updatedClip = clip.copy(
            timelineStartUs = targetStart,
            timelineDurationUs = targetDur,
            sourceInUs = newSourceIn,
            sourceOutUs = newSourceOut
        )

        return updateTrack(project, track.id) { t ->
            val mapped = t.clips.map { c ->
                when {
                    c.id == clipId -> updatedClip
                    ripple && t.type == TrackType.MAIN_VIDEO && c.timelineStartUs >= clip.timelineStartUs + clip.timelineDurationUs ->
                        c.copy(timelineStartUs = (c.timelineStartUs + endDelta).coerceAtLeast(0L))
                    else -> c
                }
            }
            t.copy(clips = mapped.sortedBy { it.timelineStartUs })
        }
    }

    /**
     * Slip Edit: shifts [sourceInUs] and [sourceOutUs] without altering timeline position or duration.
     */
    fun slipClip(project: Project, clipId: String, sourceShiftUs: Long): Project {
        return updateClip(project, clipId) { clip ->
            val span = clip.sourceOutUs - clip.sourceInUs
            val maxStart = (clip.assetDurationUs - span).coerceAtLeast(0L)
            val newIn = (clip.sourceInUs + sourceShiftUs).coerceIn(0L, maxStart)
            clip.copy(sourceInUs = newIn, sourceOutUs = newIn + span)
        }
    }

    /**
     * Slide Edit: moves clip in time while keeping total track duration invariant by adjusting neighbors.
     */
    fun slideClip(project: Project, clipId: String, deltaTimelineUs: Long): Project {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        val sorted = track.clips.sortedBy { it.timelineStartUs }
        val idx = sorted.indexOfFirst { it.id == clipId }
        if (idx <= 0 || idx >= sorted.lastIndex) return project
        val prev = sorted[idx - 1]
        val cur = sorted[idx]
        val next = sorted[idx + 1]

        val minShift = -(prev.timelineDurationUs - MIN_CLIP_DURATION_US)
        val maxShift = next.timelineDurationUs - MIN_CLIP_DURATION_US
        val clamped = deltaTimelineUs.coerceIn(minShift, maxShift)
        if (clamped == 0L) return project

        val newPrev = prev.copy(
            timelineDurationUs = prev.timelineDurationUs + clamped,
            sourceOutUs = (prev.sourceOutUs + clamped).coerceAtMost(prev.assetDurationUs.coerceAtLeast(prev.sourceOutUs + clamped))
        )
        val newCur = cur.copy(timelineStartUs = cur.timelineStartUs + clamped)
        val newNext = next.copy(
            timelineStartUs = next.timelineStartUs + clamped,
            timelineDurationUs = next.timelineDurationUs - clamped,
            sourceInUs = (next.sourceInUs + clamped).coerceAtLeast(0L)
        )
        val replaced = sorted.toMutableList().apply {
            set(idx - 1, newPrev)
            set(idx, newCur)
            set(idx + 1, newNext)
        }
        return updateTrack(project, track.id) { it.copy(clips = replaced) }
    }

    fun moveClip(project: Project, clipId: String, targetTrackId: String?, newStartUs: Long): Project {
        val srcTrack = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        if (srcTrack.isLocked) return project
        val clip = srcTrack.clips.first { it.id == clipId }
        if (clip.isLocked) return project

        val destTrack = project.tracks.firstOrNull { it.id == (targetTrackId ?: srcTrack.id) } ?: srcTrack
        if (destTrack.isLocked) return project

        val moved = clip.copy(timelineStartUs = newStartUs.coerceAtLeast(0L))
        return if (srcTrack.id == destTrack.id) {
            updateTrack(project, srcTrack.id) { t ->
                t.copy(clips = t.clips.map { if (it.id == clipId) moved else it }.sortedBy { it.timelineStartUs })
            }
        } else {
            val newTracks = project.tracks.map { t ->
                when (t.id) {
                    srcTrack.id -> t.copy(clips = t.clips.filterNot { it.id == clipId })
                    destTrack.id -> t.copy(clips = (t.clips + moved).sortedBy { it.timelineStartUs })
                    else -> t
                }
            }
            project.copy(tracks = newTracks)
        }
    }

    fun duplicateClip(project: Project, clipId: String): Project {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        val clip = track.clips.first { it.id == clipId }
        val copyClip = clip.copy(
            id = "clip_${UUID.randomUUID().toString().take(8)}",
            name = "${clip.name} Copy",
            timelineStartUs = clip.timelineStartUs + clip.timelineDurationUs
        )
        return updateTrack(project, track.id) { t ->
            t.copy(clips = (t.clips + copyClip).sortedBy { it.timelineStartUs })
        }
    }

    fun freezeFrameAtPlayhead(project: Project, clipId: String, playheadUs: Long, durationUs: Long = 3_000_000L): Project {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        val clip = track.clips.first { it.id == clipId }
        val localUs = (playheadUs - clip.timelineStartUs).coerceIn(0L, clip.timelineDurationUs)
        val sourcePts = clip.sourceInUs + SpeedRampSolver.mapTimelineLocalToSourceOffsetUs(
            localUs, clip.timelineDurationUs, (clip.sourceOutUs - clip.sourceInUs).coerceAtLeast(1L), clip.speedConfig
        )
        val frozenClip = clip.copy(
            id = "freeze_${UUID.randomUUID().toString().take(8)}",
            clipType = ClipType.IMAGE,
            name = "${clip.name} (Freeze)",
            timelineStartUs = playheadUs,
            timelineDurationUs = durationUs,
            freezeFrameAtSourceUs = sourcePts,
            audioSpec = clip.audioSpec.copy(muted = true)
        )
        return updateTrack(project, track.id) { t ->
            val shifted = t.clips.map { c ->
                if (t.type == TrackType.MAIN_VIDEO && c.timelineStartUs >= playheadUs) {
                    c.copy(timelineStartUs = c.timelineStartUs + durationUs)
                } else c
            }
            t.copy(clips = (shifted + frozenClip).sortedBy { it.timelineStartUs })
        }
    }

    fun detachAudio(project: Project, clipId: String): Project {
        val track = project.tracks.firstOrNull { t -> t.clips.any { it.id == clipId } } ?: return project
        val clip = track.clips.first { it.id == clipId }
        if (clip.assetId == null) return project

        var working = project
        var audioTrack = working.tracks.firstOrNull { it.type == TrackType.AUDIO_SFX || it.type == TrackType.AUDIO_MUSIC }
        if (audioTrack == null) {
            working = addTrack(working, TrackType.AUDIO_MUSIC, "Extracted Audio")
            audioTrack = working.tracks.last()
        }
        val audioClip = Clip(
            id = "aud_${UUID.randomUUID().toString().take(8)}",
            assetId = clip.assetId,
            sourceUriSnapshot = clip.sourceUriSnapshot,
            clipType = ClipType.AUDIO,
            name = "${clip.name} Audio",
            sourceInUs = clip.sourceInUs,
            sourceOutUs = clip.sourceOutUs,
            timelineStartUs = clip.timelineStartUs,
            timelineDurationUs = clip.timelineDurationUs,
            assetDurationUs = clip.assetDurationUs,
            speedConfig = clip.speedConfig,
            audioSpec = clip.audioSpec.copy(muted = false)
        )
        working = updateClip(working, clipId) { it.copy(audioSpec = it.audioSpec.copy(muted = true), isAudioLinked = false) }
        return appendClip(working, audioTrack.id, audioClip)
    }

    fun applySpeedConfig(project: Project, clipId: String, speedConfig: SpeedConfig): Project {
        return updateClip(project, clipId) { clip ->
            val span = (clip.sourceOutUs - clip.sourceInUs).coerceAtLeast(1L)
            val newDur = SpeedRampSolver.computeTimelineDurationUs(span, speedConfig)
            clip.copy(speedConfig = speedConfig, timelineDurationUs = newDur)
        }
    }

    fun createCompoundClip(project: Project, clipIds: Set<String>, name: String = "Compound Clip"): Project {
        if (clipIds.size < 2) return project
        val selected = project.tracks.flatMap { it.clips }.filter { it.id in clipIds }
        if (selected.size < 2) return project
        val minStart = selected.minOf { it.timelineStartUs }
        val maxEnd = selected.maxOf { it.timelineStartUs + it.timelineDurationUs }

        val normalizedChildren = selected.map { it.copy(timelineStartUs = it.timelineStartUs - minStart) }
        val compound = Clip(
            id = "comp_${UUID.randomUUID().toString().take(8)}",
            clipType = ClipType.COMPOUND,
            name = name,
            timelineStartUs = minStart,
            timelineDurationUs = maxEnd - minStart,
            compoundClips = normalizedChildren
        )

        val firstTrackId = project.tracks.firstOrNull { t -> t.clips.any { it.id in clipIds } }?.id ?: return project
        val stripped = project.tracks.map { t ->
            t.copy(clips = t.clips.filterNot { it.id in clipIds })
        }
        return updateTrack(project.copy(tracks = stripped), firstTrackId) { t ->
            t.copy(clips = (t.clips + compound).sortedBy { it.timelineStartUs })
        }
    }

    fun computeSnapCandidates(project: Project, excludeClipId: String? = null): List<Long> {
        val points = HashSet<Long>()
        points.add(0L)
        project.markers.forEach { points.add(it.timeUs) }
        project.tracks.forEach { t ->
            t.clips.forEach { c ->
                if (c.id != excludeClipId) {
                    points.add(c.timelineStartUs)
                    points.add(c.timelineStartUs + c.timelineDurationUs)
                }
            }
        }
        return points.sorted()
    }

    fun snapTime(candidateUs: Long, snapTargets: List<Long>, toleranceUs: Long): Long {
        if (snapTargets.isEmpty()) return candidateUs.coerceAtLeast(0L)
        var best = candidateUs
        var bestDist = Long.MAX_VALUE
        for (target in snapTargets) {
            val d = abs(target - candidateUs)
            if (d <= toleranceUs && d < bestDist) {
                bestDist = d
                best = target
            }
        }
        return best.coerceAtLeast(0L)
    }

    fun evaluateRenderFramePlan(project: Project, playheadUs: Long): RenderFramePlan {
        val layers = mutableListOf<EvaluatedClipFrame>()
        val sortedTracks = project.tracks.filter { it.isVisible }.sortedBy { it.zIndex }

        for (track in sortedTracks) {
            if (track.type == TrackType.AUDIO_MUSIC || track.type == TrackType.AUDIO_VOICEOVER || track.type == TrackType.AUDIO_SFX) {
                continue
            }
            for (clip in track.clips) {
                val endUs = clip.timelineStartUs + clip.timelineDurationUs
                if (playheadUs in clip.timelineStartUs until endUs) {
                    val localUs = playheadUs - clip.timelineStartUs
                    val progress = (localUs.toFloat() / clip.timelineDurationUs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f)
                    val sourceSpan = (clip.sourceOutUs - clip.sourceInUs).coerceAtLeast(1L)
                    val mappedPts = if (clip.freezeFrameAtSourceUs != null) {
                        clip.freezeFrameAtSourceUs!!
                    } else {
                        val offset = SpeedRampSolver.mapTimelineLocalToSourceOffsetUs(
                            localUs, clip.timelineDurationUs, sourceSpan, clip.speedConfig
                        )
                        if (clip.isReversed) (clip.sourceOutUs - offset).coerceIn(clip.sourceInUs, clip.sourceOutUs)
                        else (clip.sourceInUs + offset).coerceIn(clip.sourceInUs, clip.sourceOutUs)
                    }
                    val evaluated = KeyframeEvaluator.evaluateEvaluatedClipValues(clip, localUs)
                    val transOut = clip.transitionOut
                    var transProgress = 0f
                    if (transOut != null && transOut.durationUs > 0L) {
                        val transStart = (clip.timelineDurationUs - transOut.durationUs).coerceAtLeast(0L)
                        if (localUs >= transStart) {
                            transProgress = ((localUs - transStart).toFloat() / transOut.durationUs.toFloat()).coerceIn(0f, 1f)
                        }
                    }
                    layers.add(
                        EvaluatedClipFrame(
                            clip = clip,
                            track = track,
                            sourcePtsUs = mappedPts,
                            normalizedProgress = progress,
                            evaluatedValues = evaluated,
                            activeTransitionOut = if (transProgress > 0f) transOut else null,
                            transitionProgress = transProgress
                        )
                    )
                }
            }
        }
        return RenderFramePlan(
            playheadUs = TimeFormatters.snapToFrameGrid(playheadUs, project.settings.fps),
            canvasWidth = project.settings.width,
            canvasHeight = project.settings.height,
            activeLayers = layers
        )
    }

    fun updateTrack(project: Project, trackId: String, updater: (Track) -> Track): Project {
        return project.copy(tracks = project.tracks.map { if (it.id == trackId) updater(it) else it })
    }

    fun updateClip(project: Project, clipId: String, updater: (Clip) -> Clip): Project {
        return project.copy(
            tracks = project.tracks.map { t ->
                if (t.clips.any { it.id == clipId }) {
                    t.copy(clips = t.clips.map { if (it.id == clipId) updater(it) else it })
                } else t
            }
        )
    }

    fun addMarker(project: Project, timeUs: Long, label: String, isBeat: Boolean = false): Project {
        val m = Marker("mk_${UUID.randomUUID().toString().take(6)}", timeUs.coerceAtLeast(0L), label, isBeatMarker = isBeat)
        return project.copy(markers = (project.markers + m).sortedBy { it.timeUs })
    }

    fun upsertKeyframe(
        clip: Clip,
        property: AnimatableProperty,
        localTimeUs: Long,
        value: Float
    ): Clip {
        val clampedTime = localTimeUs.coerceIn(0L, clip.timelineDurationUs)
        val existingTrack = clip.keyframeTracks.firstOrNull { it.property == property }
        val newTrack = if (existingTrack == null) {
            KeyframeTrack(property, listOf(Keyframe("kf_${UUID.randomUUID().toString().take(6)}", clampedTime, value)))
        } else {
            val filtered = existingTrack.keyframes.filterNot { abs(it.localTimeUs - clampedTime) < 20_000L }
            val updatedKfs = (filtered + Keyframe("kf_${UUID.randomUUID().toString().take(6)}", clampedTime, value))
                .sortedBy { it.localTimeUs }
            KeyframeTrack(property, updatedKfs)
        }
        val otherTracks = clip.keyframeTracks.filterNot { it.property == property }
        return clip.copy(keyframeTracks = otherTracks + newTrack)
    }
}
