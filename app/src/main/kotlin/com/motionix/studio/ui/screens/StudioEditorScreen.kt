package com.motionix.studio.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Compare
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motionix.studio.core.common.TimeFormatters
import com.motionix.studio.core.designsystem.LocalMotionixTokens
import com.motionix.studio.core.designsystem.MotionixColorWheel
import com.motionix.studio.core.designsystem.MotionixCurveEditorCanvas
import com.motionix.studio.core.designsystem.MotionixScopePlot
import com.motionix.studio.core.projectmodel.AnimatableProperty
import com.motionix.studio.core.projectmodel.AspectRatioPreset
import com.motionix.studio.core.projectmodel.BlendMode
import com.motionix.studio.core.projectmodel.ChromaKeySpec
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.ClipType
import com.motionix.studio.core.projectmodel.ColorGradeSpec
import com.motionix.studio.core.projectmodel.ColorWheelOffset
import com.motionix.studio.core.projectmodel.EffectInstance
import com.motionix.studio.core.projectmodel.FrameInterpolationMode
import com.motionix.studio.core.projectmodel.MaskShape
import com.motionix.studio.core.projectmodel.MaskType
import com.motionix.studio.core.projectmodel.MediaType
import com.motionix.studio.core.projectmodel.ParticleKind
import com.motionix.studio.core.projectmodel.SpeedConfig
import com.motionix.studio.core.projectmodel.SpeedPoint
import com.motionix.studio.core.projectmodel.TextAnimationKind
import com.motionix.studio.core.projectmodel.TextLayerSpec
import com.motionix.studio.core.projectmodel.Track
import com.motionix.studio.core.projectmodel.TrackType
import com.motionix.studio.core.projectmodel.TransitionInstance
import com.motionix.studio.core.projectmodel.VectorShapeKind
import com.motionix.studio.engine.rendering.RenderCatalog
import com.motionix.studio.engine.timeline.TimelineOperations
import com.motionix.studio.ui.EditorToolTab
import com.motionix.studio.ui.MotionixViewModel
import java.util.UUID
import kotlin.math.abs

@Composable
fun StudioEditorScreen(
    vm: MotionixViewModel,
    isExpandedWidth: Boolean,
    onBack: () -> Unit,
    onOpenExport: () -> Unit
) {
    val project by vm.activeProject.collectAsStateWithLifecycle()
    val playheadUs by vm.playheadUs.collectAsStateWithLifecycle()
    val isPlaying by vm.isPlaying.collectAsStateWithLifecycle()
    val selectedClipId by vm.selectedClipId.collectAsStateWithLifecycle()
    val activeTab by vm.activeToolTab.collectAsStateWithLifecycle()
    val showGuides by vm.showSafeGuides.collectAsStateWithLifecycle()
    val showScopes by vm.showScopesOverlay.collectAsStateWithLifecycle()
    val scopeData by vm.scopeData.collectAsStateWithLifecycle()
    val toastMsg by vm.studioToast.collectAsStateWithLifecycle()
    val tokens = LocalMotionixTokens.current

    var fullscreenPreview by remember { mutableStateOf(false) }
    var pxPerSec by remember { mutableFloatStateOf(72f) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMsg) {
        toastMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStudioToast()
        }
    }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) vm.importMediaUris(uris)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Top Studio Bar
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 4.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        IconButton(onClick = { vm.pausePlayback(); onBack() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back")
                        }
                        Column {
                            Text(project.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${project.settings.width}x${project.settings.height} • ${project.settings.fps.toInt()}fps",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { vm.undo() }, enabled = vm.canUndo) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, "Undo")
                        }
                        IconButton(onClick = { vm.redo() }, enabled = vm.canRedo) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, "Redo")
                        }
                        IconButton(onClick = { vm.saveCheckpointSnapshot() }) {
                            Icon(Icons.Rounded.BookmarkAdd, "Save Snapshot")
                        }
                        Button(onClick = onOpenExport, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp)) {
                            Icon(Icons.Rounded.Upload, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Export")
                        }
                    }
                }
            }

            if (fullscreenPreview) {
                Box(Modifier.weight(1f).fillMaxWidth().background(tokens.previewSurroundColor)) {
                    StudioPreviewMonitor(
                        vm = vm,
                        projectRatio = (project.settings.width.toFloat() / project.settings.height.coerceAtLeast(1)).coerceIn(0.4f, 2.4f),
                        showGuides = showGuides,
                        selectedClipId = selectedClipId,
                        modifier = Modifier.align(Alignment.Center)
                    )
                    OutlinedButton(
                        onClick = { fullscreenPreview = false },
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp)
                    ) { Text("Exit Fullscreen") }
                }
            } else {
                // Main Workspace Area
                Box(
                    modifier = Modifier
                        .weight(if (isExpandedWidth) 0.48f else 0.36f)
                        .fillMaxWidth()
                        .background(tokens.previewSurroundColor)
                ) {
                    StudioPreviewMonitor(
                        vm = vm,
                        projectRatio = (project.settings.width.toFloat() / project.settings.height.coerceAtLeast(1)).coerceIn(0.4f, 2.4f),
                        showGuides = showGuides,
                        selectedClipId = selectedClipId,
                        modifier = Modifier.align(Alignment.Center).padding(6.dp)
                    )

                    // Top-left live scopes overlay if enabled
                    if (showScopes && scopeData != null) {
                        Box(Modifier.align(Alignment.TopStart).width(160.dp).padding(8.dp)) {
                            MotionixScopePlot(
                                scopeData!!.lumaBins,
                                scopeData!!.redBins,
                                scopeData!!.greenBins,
                                scopeData!!.blueBins
                            )
                        }
                    }

                    // Monitor Quick Overlay Controls
                    Row(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        IconButton(onClick = { vm.toggleSafeGuides() }) {
                            Icon(Icons.Rounded.GridOn, "Guides", tint = if (showGuides) MaterialTheme.colorScheme.primary else Color.White)
                        }
                        IconButton(onClick = { vm.toggleScopes() }) {
                            Icon(Icons.Rounded.Equalizer, "Scopes", tint = if (showScopes) MaterialTheme.colorScheme.primary else Color.White)
                        }
                        IconButton(
                            onClick = {},
                            modifier = Modifier.pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        vm.setBeforeAfterBypass(true)
                                        tryAwaitRelease()
                                        vm.setBeforeAfterBypass(false)
                                    }
                                )
                            }
                        ) {
                            Icon(Icons.Rounded.Compare, "Hold Before/After", tint = Color.White)
                        }
                        IconButton(onClick = { fullscreenPreview = true }) {
                            Icon(Icons.Rounded.Fullscreen, "Fullscreen", tint = Color.White)
                        }
                    }
                }

                // Transport Bar
                Surface(color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "${TimeFormatters.formatDuration(playheadUs, true, project.settings.fps)} / ${TimeFormatters.formatDuration(project.totalDurationUs)}",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { vm.stepFrame(-1) }) {
                                Icon(Icons.Rounded.SkipPrevious, "Previous Frame")
                            }
                            IconButton(onClick = { vm.togglePlayPause() }) {
                                Icon(
                                    if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    "Play/Pause",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            IconButton(onClick = { vm.stepFrame(1) }) {
                                Icon(Icons.Rounded.SkipNext, "Next Frame")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { pxPerSec = (pxPerSec / 1.35f).coerceIn(14f, 480f) }) {
                                Icon(Icons.Rounded.ZoomOut, "Zoom Out")
                            }
                            IconButton(onClick = { pxPerSec = (pxPerSec * 1.35f).coerceIn(14f, 480f) }) {
                                Icon(Icons.Rounded.ZoomIn, "Zoom In")
                            }
                            FilledTonalButton(
                                onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Icon(Icons.Rounded.Add, null, Modifier.size(16.dp))
                                Text("Media")
                            }
                        }
                    }
                }

                // Multitrack Timeline Canvas
                MultitrackTimelineSection(
                    vm = vm,
                    pxPerSec = pxPerSec,
                    onZoomChange = { factor -> pxPerSec = (pxPerSec * factor).coerceIn(14f, 480f) },
                    modifier = Modifier.weight(if (isExpandedWidth) 0.28f else 0.31f).fillMaxWidth()
                )

                // Contextual Tool Inspector Sheet
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.weight(if (isExpandedWidth) 0.24f else 0.33f).fillMaxWidth()
                ) {
                    Column(Modifier.fillMaxSize()) {
                        // Tool Tab Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            EditorToolTab.entries.forEach { tab ->
                                val active = tab == activeTab
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (active) MaterialTheme.colorScheme.primary else Color.Transparent,
                                    modifier = Modifier.clickable { vm.selectToolTab(tab) }
                                ) {
                                    Text(
                                        tab.label,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Inspector Content
                        Box(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp)) {
                            EditorToolInspector(vm = vm, activeTab = activeTab)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioPreviewMonitor(
    vm: MotionixViewModel,
    projectRatio: Float,
    showGuides: Boolean,
    selectedClipId: String?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .aspectRatio(projectRatio)
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black)
            .pointerInput(selectedClipId) {
                detectTransformGestures { _, pan, zoom, rotation ->
                    val cid = selectedClipId ?: return@detectTransformGestures
                    val dxNorm = pan.x / size.width.coerceAtLeast(1)
                    val dyNorm = pan.y / size.height.coerceAtLeast(1)
                    vm.commitTimelineEdit("Transform Gesture", transactionId = "tx_transform_$cid") { proj ->
                        TimelineOperations.updateClip(proj, cid) { clip ->
                            val t = clip.transform
                            clip.copy(
                                transform = t.copy(
                                    posX = (t.posX + dxNorm).coerceIn(-1.5f, 1.5f),
                                    posY = (t.posY + dyNorm).coerceIn(-1.5f, 1.5f),
                                    scaleX = (t.scaleX * zoom).coerceIn(0.1f, 6f),
                                    scaleY = (t.scaleY * zoom).coerceIn(0.1f, 6f),
                                    rotationDeg = (t.rotationDeg + rotation) % 360f
                                )
                            )
                        }
                    }
                }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            vm.attachPreviewSurface(holder.surface, width, height)
                        }
                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            vm.attachPreviewSurface(holder.surface, width, height)
                        }
                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            vm.attachPreviewSurface(null, 0, 0)
                        }
                    })
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        DisposableEffect(Unit) {
            onDispose { vm.attachPreviewSurface(null, 0, 0) }
        }

        if (showGuides) {
            Canvas(Modifier.fillMaxSize()) {
                val c = Color.White.copy(alpha = 0.45f)
                // Rule of thirds + center crosshairs + 90% title safe frame
                drawLine(c, Offset(size.width / 3f, 0f), Offset(size.width / 3f, size.height), 1f)
                drawLine(c, Offset(2f * size.width / 3f, 0f), Offset(2f * size.width / 3f, size.height), 1f)
                drawLine(c, Offset(0f, size.height / 3f), Offset(size.width, size.height / 3f), 1f)
                drawLine(c, Offset(0f, 2f * size.height / 3f), Offset(size.width, 2f * size.height / 3f), 1f)
                drawRect(
                    color = Color(0x8822D3EE),
                    topLeft = Offset(size.width * 0.08f, size.height * 0.08f),
                    size = Size(size.width * 0.84f, size.height * 0.84f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f)
                )
            }
        }
    }
}

@Composable
private fun MultitrackTimelineSection(
    vm: MotionixViewModel,
    pxPerSec: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val project by vm.activeProject.collectAsStateWithLifecycle()
    val playheadUs by vm.playheadUs.collectAsStateWithLifecycle()
    val selectedClipId by vm.selectedClipId.collectAsStateWithLifecycle()
    val peaks by vm.waveformPeaks.collectAsStateWithLifecycle()
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val tokens = LocalMotionixTokens.current
    val haptic = LocalHapticFeedback.current
    val hScroll = rememberScrollState()

    val totalSec = (project.totalDurationUs / 1_000_000f).coerceAtLeast(10f) + 6f
    val timelineWidthDp = (totalSec * pxPerSec).dp

    Column(modifier = modifier.background(MaterialTheme.colorScheme.background)) {
        Row(Modifier.fillMaxSize()) {
            // Left Pinned Track Headers
            Column(
                modifier = Modifier
                    .width(72.dp)
                    .fillMaxHeight()
                    .background(MaterialTheme.colorScheme.surface)
                    .verticalScroll(rememberScrollState())
            ) {
                Box(Modifier.height(22.dp).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text("Tracks", style = MaterialTheme.typography.labelSmall)
                }
                project.tracks.forEach { track ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((56 * prefs.timelineTrackScale).dp)
                            .padding(2.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(track.colorLabelArgb).copy(alpha = 0.45f))
                            .padding(4.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(track.name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            Icon(
                                if (track.isVisible) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                contentDescription = "Toggle Visible",
                                modifier = Modifier.size(15.dp).clickable { vm.toggleTrackVisible(track.id) }
                            )
                            Icon(
                                if (track.isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = "Mute",
                                modifier = Modifier.size(15.dp).clickable { vm.toggleTrackMute(track.id) }
                            )
                            Icon(
                                if (track.isLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                                contentDescription = "Lock",
                                modifier = Modifier.size(15.dp).clickable { vm.toggleTrackLock(track.id) }
                            )
                        }
                    }
                }
            }

            // Scrollable & Zoomable Timeline Tracks + Ruler + Playhead
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (abs(zoom - 1f) > 0.01f) onZoomChange(zoom)
                        }
                    }
                    .horizontalScroll(hScroll)
            ) {
                Box(modifier = Modifier.width(timelineWidthDp).fillMaxHeight()) {
                    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                        // Time Ruler (tap/drag to scrub playhead)
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(22.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .pointerInput(pxPerSec) {
                                    detectTapGestures { off ->
                                        val sec = (off.x / density) / pxPerSec
                                        vm.seekToUs((sec * 1_000_000L).toLong())
                                    }
                                }
                                .pointerInput(pxPerSec) {
                                    detectDragGestures { change, _ ->
                                        change.consume()
                                        val sec = (change.position.x / density) / pxPerSec
                                        vm.seekToUs((sec * 1_000_000L).toLong())
                                    }
                                }
                        ) {
                            val stepSec = if (pxPerSec > 120f) 1 else if (pxPerSec > 40f) 2 else 5
                            var s = 0
                            while (s < totalSec) {
                                val x = s * pxPerSec * density
                                drawLine(Color.Gray, Offset(x, size.height * 0.45f), Offset(x, size.height), 1.5f)
                                s += stepSec
                            }
                            project.markers.forEach { m ->
                                val mx = (m.timeUs / 1_000_000f) * pxPerSec * density
                                drawCircle(Color(m.colorArgb), radius = 4.dp.toPx(), center = Offset(mx, size.height * 0.35f))
                            }
                        }

                        // Track Rows
                        project.tracks.forEach { track ->
                            TrackRowCanvas(
                                track = track,
                                pxPerSec = pxPerSec,
                                trackHeightDp = 56f * prefs.timelineTrackScale,
                                selectedClipId = selectedClipId,
                                peaks = peaks,
                                trackColor = when (track.type) {
                                    TrackType.MAIN_VIDEO -> tokens.trackVideoColor
                                    TrackType.OVERLAY_VIDEO, TrackType.IMAGE -> tokens.trackOverlayColor
                                    TrackType.AUDIO_MUSIC, TrackType.AUDIO_VOICEOVER, TrackType.AUDIO_SFX -> tokens.trackAudioColor
                                    TrackType.ADJUSTMENT -> tokens.trackAdjustmentColor
                                    else -> tokens.trackTextColor
                                },
                                keyframeColor = tokens.keyframeCyan,
                                onSelectClip = { cid -> vm.selectClip(cid) },
                                onMoveClip = { cid, newStart ->
                                    val snapped = if (project.settings.snappingEnabled) {
                                        val cands = TimelineOperations.computeSnapCandidates(project, cid)
                                        val tolUs = ((12f / pxPerSec) * 1_000_000L).toLong()
                                        val sVal = TimelineOperations.snapTime(newStart, cands, tolUs)
                                        if (sVal != newStart && prefs.hapticSnapEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        sVal
                                    } else newStart
                                    vm.commitTimelineEdit("Move Clip", "tx_move_$cid") {
                                        TimelineOperations.moveClip(it, cid, null, snapped)
                                    }
                                }
                            )
                        }
                    }

                    // Playhead Indicator Line
                    Canvas(Modifier.fillMaxSize()) {
                        val px = (playheadUs / 1_000_000f) * pxPerSec * density
                        drawLine(Color.White, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2.dp.toPx())
                        val head = Path().apply {
                            moveTo(px - 6.dp.toPx(), 0f)
                            lineTo(px + 6.dp.toPx(), 0f)
                            lineTo(px, 10.dp.toPx())
                            close()
                        }
                        drawPath(head, color = Color(0xFF00F0FF))
                    }
                }
            }
        }
    }
}

@Composable
private fun TrackRowCanvas(
    track: Track,
    pxPerSec: Float,
    trackHeightDp: Float,
    selectedClipId: String?,
    peaks: Map<String, FloatArray>,
    trackColor: Color,
    keyframeColor: Color,
    onSelectClip: (String) -> Unit,
    onMoveClip: (String, Long) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(trackHeightDp.dp)
            .background(Color.Black.copy(alpha = 0.18f))
    ) {
        track.clips.forEach { clip ->
            val leftDp = ((clip.timelineStartUs / 1_000_000f) * pxPerSec).dp
            val widthDp = ((clip.timelineDurationUs / 1_000_000f) * pxPerSec).coerceAtLeast(22f).dp
            val isSelected = clip.id == selectedClipId

            Box(
                modifier = Modifier
                    .padding(start = leftDp, top = 3.dp, bottom = 3.dp)
                    .width(widthDp)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(6.dp))
                    .background(trackColor.copy(alpha = 0.88f))
                    .clickable { onSelectClip(clip.id) }
                    .pointerInput(clip.id, pxPerSec) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            val deltaUs = ((dragAmount.x / density) / pxPerSec * 1_000_000L).toLong()
                            onMoveClip(clip.id, (clip.timelineStartUs + deltaUs).coerceAtLeast(0L))
                        }
                    }
            ) {
                // Draw waveform peaks + keyframe diamonds + selection border
                val clipPeaks = clip.assetId?.let { peaks[it] }
                Canvas(Modifier.fillMaxSize()) {
                    if (clipPeaks != null && clipPeaks.isNotEmpty()) {
                        val bars = minOf(clipPeaks.size, (size.width / 3f).toInt().coerceAtLeast(8))
                        val barW = size.width / bars
                        val midY = size.height * 0.65f
                        for (b in 0 until bars) {
                            val idx = (b * clipPeaks.size) / bars
                            val amp = clipPeaks[idx] * size.height * 0.48f
                            drawLine(
                                Color.White.copy(alpha = 0.6f),
                                Offset(b * barW, midY - amp * 0.5f),
                                Offset(b * barW, midY + amp * 0.5f),
                                strokeWidth = 1.5f
                            )
                        }
                    }
                    // Keyframe diamonds
                    clip.keyframeTracks.flatMap { it.keyframes }.forEach { kf ->
                        val frac = kf.localTimeUs.toFloat() / clip.timelineDurationUs.coerceAtLeast(1L).toFloat()
                        val kx = frac * size.width
                        val ky = size.height - 8.dp.toPx()
                        val d = 4.dp.toPx()
                        val path = Path().apply {
                            moveTo(kx, ky - d); lineTo(kx + d, ky); lineTo(kx, ky + d); lineTo(kx - d, ky); close()
                        }
                        drawPath(path, keyframeColor)
                    }
                    if (isSelected) {
                        drawRoundRect(
                            color = Color.White,
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(2.2.dp.toPx())
                        )
                    }
                }
                Text(
                    clip.name,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorToolInspector(vm: MotionixViewModel, activeTab: EditorToolTab) {
    val project by vm.activeProject.collectAsStateWithLifecycle()
    val playheadUs by vm.playheadUs.collectAsStateWithLifecycle()
    val selectedId by vm.selectedClipId.collectAsStateWithLifecycle()
    val clip = project.tracks.flatMap { it.clips }.firstOrNull { it.id == selectedId }
    val assets by vm.assets.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importMediaUris(listOf(uri), MediaType.AUDIO)
    }
    val srtImport = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: ""
            vm.applySubtitlesFromText(content, uri.toString().endsWith(".vtt", true))
        }
    }
    val srtExport = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) vm.exportSubtitlesToUri(uri, asVtt = false)
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.toggleVoiceoverRecording()
    }

    when (activeTab) {
        EditorToolTab.EDIT -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Timeline & Transform Tools", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { vm.splitSelectedAtPlayhead() }, enabled = clip != null) {
                        Icon(Icons.Rounded.ContentCut, null, Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Split")
                    }
                    FilledTonalButton(
                        onClick = {
                            val target = clip ?: return@FilledTonalButton
                            val newDur = (target.timelineStartUs + target.timelineDurationUs - playheadUs).coerceAtLeast(100_000L)
                            vm.commitTimelineEdit("Trim Head") { p -> TimelineOperations.trimClip(p, target.id, playheadUs, newDur, project.settings.rippleModeEnabled) }
                        },
                        enabled = clip != null && playheadUs > clip.timelineStartUs
                    ) { Text("Trim Left") }
                    FilledTonalButton(
                        onClick = {
                            val target = clip ?: return@FilledTonalButton
                            val newDur = (playheadUs - target.timelineStartUs).coerceAtLeast(100_000L)
                            vm.commitTimelineEdit("Trim Tail") { p -> TimelineOperations.trimClip(p, target.id, null, newDur, project.settings.rippleModeEnabled) }
                        },
                        enabled = clip != null && playheadUs < (clip.timelineStartUs + clip.timelineDurationUs)
                    ) { Text("Trim Right") }
                    FilledTonalButton(onClick = { vm.duplicateSelected() }, enabled = clip != null) { Text("Duplicate") }
                    FilledTonalButton(onClick = { vm.freezeFrameSelected() }, enabled = clip != null) { Text("Freeze") }
                    FilledTonalButton(onClick = { vm.toggleReverseSelected() }, enabled = clip != null) {
                        Text(if (clip?.isReversed == true) "Un-Reverse" else "Reverse")
                    }
                    FilledTonalButton(onClick = { vm.detachAudioSelected() }, enabled = clip != null) { Text("Detach Audio") }
                    FilledTonalButton(onClick = { vm.slipSelected(500_000L) }, enabled = clip != null) { Text("Slip +0.5s") }
                    FilledTonalButton(onClick = { vm.addMarkerAtPlayhead() }) { Text("+ Marker") }
                    OutlinedButton(onClick = { vm.deleteSelected(ripple = true) }, enabled = clip != null) {
                        Icon(Icons.Rounded.Delete, null, Modifier.size(16.dp)); Text("Delete")
                    }
                }
                if (clip != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            vm.commitTimelineEdit("Flip H") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(transform = it.transform.copy(flipH = !it.transform.flipH)) } }
                        }) { Text("Flip H") }
                        OutlinedButton(onClick = {
                            vm.commitTimelineEdit("Flip V") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(transform = it.transform.copy(flipV = !it.transform.flipV)) } }
                        }) { Text("Flip V") }
                        OutlinedButton(onClick = {
                            vm.commitTimelineEdit("Rotate 90°") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(transform = it.transform.copy(rotationDeg = (it.transform.rotationDeg + 90f) % 360f)) } }
                        }) { Text("+90°") }
                        OutlinedButton(onClick = {
                            vm.commitTimelineEdit("Reset Transform") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(transform = com.motionix.studio.core.projectmodel.Transform2D()) } }
                        }) { Text("Reset Pos") }
                    }
                }
                Text("Canvas Ratio", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AspectRatioPreset.entries.filter { it != AspectRatioPreset.CUSTOM }.forEach { preset ->
                        AssistChip(
                            onClick = { vm.updateAspectRatio(preset) },
                            label = { Text(preset.label) },
                            border = if (project.settings.aspectRatio == preset) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                        )
                    }
                }
                if (clip != null) {
                    Text("Opacity (${(clip.opacity * 100).toInt()}%) & Blend Mode", style = MaterialTheme.typography.labelLarge)
                    Slider(
                        value = clip.opacity,
                        onValueChange = { v -> vm.commitTimelineEdit("Opacity", "tx_op_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(opacity = v) } } }
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BlendMode.entries.forEach { bm ->
                            AssistChip(
                                onClick = { vm.commitTimelineEdit("Blend ${bm.name}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(blendMode = bm) } } },
                                label = { Text(bm.name) },
                                border = if (clip.blendMode == bm) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }
                }
            }
        }

        EditorToolTab.AUDIO -> {
            val isRec by vm.isRecordingVoiceover.collectAsStateWithLifecycle()
            val micLvl by vm.voiceoverInputLevel.collectAsStateWithLifecycle()
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { audioPicker.launch(arrayOf("audio/*")) }) { Text("+ Import Audio") }
                    Button(
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                vm.toggleVoiceoverRecording()
                            } else {
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = if (isRec) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error) else ButtonDefaults.buttonColors()
                    ) {
                        Icon(if (isRec) Icons.Rounded.Stop else Icons.Rounded.Mic, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (isRec) "Stop VO" else "Record VO")
                    }
                }
                if (isRec) {
                    LinearProgressIndicator(progress = { micLvl }, modifier = Modifier.fillMaxWidth())
                }
                Text("Offline Bundled Sound Effects", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    assets.sfx.forEach { sfx ->
                        AssistChip(onClick = { vm.addBundledSfxToTimeline(sfx) }, label = { Text("+ ${sfx.substringBeforeLast('.')}") })
                    }
                }
                if (clip != null) {
                    Text("Volume (${(clip.audioSpec.volume * 100).toInt()}%) • Pan (${"%.2f".format(clip.audioSpec.pan)})", style = MaterialTheme.typography.labelLarge)
                    Slider(value = clip.audioSpec.volume, valueRange = 0f..2f, onValueChange = { v ->
                        vm.commitTimelineEdit("Volume", "tx_vol_${clip.id}") { p ->
                            TimelineOperations.updateClip(p, clip.id) { it.copy(audioSpec = it.audioSpec.copy(volume = v)) }
                        }
                    })
                    Slider(value = clip.audioSpec.pan, valueRange = -1f..1f, onValueChange = { pan ->
                        vm.commitTimelineEdit("Pan", "tx_pan_${clip.id}") { p ->
                            TimelineOperations.updateClip(p, clip.id) { it.copy(audioSpec = it.audioSpec.copy(pan = pan)) }
                        }
                    })
                    Text("Fade In (${clip.audioSpec.fadeInUs / 1000}ms) • Fade Out (${clip.audioSpec.fadeOutUs / 1000}ms)", style = MaterialTheme.typography.labelSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Slider(value = (clip.audioSpec.fadeInUs / 1_000_000f).coerceIn(0f, 3f), valueRange = 0f..3f, modifier = Modifier.weight(1f), onValueChange = { s ->
                            vm.commitTimelineEdit("Fade In", "tx_fi_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(audioSpec = it.audioSpec.copy(fadeInUs = (s * 1_000_000L).toLong())) } }
                        })
                        Slider(value = (clip.audioSpec.fadeOutUs / 1_000_000f).coerceIn(0f, 3f), valueRange = 0f..3f, modifier = Modifier.weight(1f), onValueChange = { s ->
                            vm.commitTimelineEdit("Fade Out", "tx_fo_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(audioSpec = it.audioSpec.copy(fadeOutUs = (s * 1_000_000L).toLong())) } }
                        })
                    }
                    Text("5-Band EQ & Reverb / Delay", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        clip.audioSpec.automation.eqBands.forEachIndexed { idx, band ->
                            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("${band.frequencyHz.toInt()}", style = MaterialTheme.typography.labelSmall)
                                Slider(
                                    value = band.gainDb,
                                    valueRange = -12f..12f,
                                    onValueChange = { db ->
                                        val updated = clip.audioSpec.automation.eqBands.toMutableList()
                                        updated[idx] = band.copy(gainDb = db)
                                        vm.commitTimelineEdit("EQ Band", "tx_eq_${clip.id}_$idx") { p ->
                                            TimelineOperations.updateClip(p, clip.id) { it.copy(audioSpec = it.audioSpec.copy(automation = it.audioSpec.automation.copy(eqBands = updated))) }
                                        }
                                    }
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Duck Music Under Voiceover")
                        Switch(checked = clip.audioSpec.automation.duckingTarget, onCheckedChange = { d ->
                            vm.commitTimelineEdit("Auto Ducking") { p ->
                                TimelineOperations.updateClip(p, clip.id) { it.copy(audioSpec = it.audioSpec.copy(automation = it.audioSpec.automation.copy(duckingTarget = d))) }
                            }
                        })
                    }
                    Text("Noise Reduction (${(clip.audioSpec.automation.noiseReduction * 100).toInt()}%) • Reverb (${(clip.audioSpec.automation.reverbMix * 100).toInt()}%)")
                    Slider(value = clip.audioSpec.automation.noiseReduction, onValueChange = { nr ->
                        vm.commitTimelineEdit("Denoiser", "tx_nr_${clip.id}") { p ->
                            TimelineOperations.updateClip(p, clip.id) { it.copy(audioSpec = it.audioSpec.copy(automation = it.audioSpec.automation.copy(noiseReduction = nr))) }
                        }
                    })
                    Slider(value = clip.audioSpec.automation.reverbMix, onValueChange = { rv ->
                        vm.commitTimelineEdit("Reverb", "tx_rv_${clip.id}") { p ->
                            TimelineOperations.updateClip(p, clip.id) { it.copy(audioSpec = it.audioSpec.copy(automation = it.audioSpec.automation.copy(reverbMix = rv))) }
                        }
                    })
                }
            }
        }

        EditorToolTab.TEXT -> {
            var newText by remember(clip?.id) { mutableStateOf(clip?.textSpec?.text ?: "MOTIONIX") }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.addTextLayer(TextLayerSpec(text = newText)) }) { Text("+ Add Text Layer") }
                    OutlinedButton(onClick = { srtImport.launch(arrayOf("*/*")) }) { Text("Import SRT/VTT") }
                    OutlinedButton(onClick = { srtExport.launch("motionix_captions.srt") }) { Text("Export SRT") }
                }
                OutlinedTextField(
                    value = newText,
                    onValueChange = { txt ->
                        newText = txt
                        if (clip?.textSpec != null) {
                            vm.commitTimelineEdit("Edit Text", "tx_txt_${clip.id}") { p ->
                                TimelineOperations.updateClip(p, clip.id) { it.copy(textSpec = it.textSpec?.copy(text = txt), name = txt.take(18)) }
                            }
                        }
                    },
                    label = { Text("Text Content") },
                    modifier = Modifier.fillMaxWidth()
                )
                if (clip?.textSpec != null) {
                    Text("Font Family", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        assets.fonts.forEach { f ->
                            AssistChip(
                                onClick = { vm.commitTimelineEdit("Font") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(textSpec = it.textSpec?.copy(fontAssetName = f)) } } },
                                label = { Text(f.substringBefore('-')) },
                                border = if (clip.textSpec?.fontAssetName == f) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }
                    Text("Kinetic In-Animation", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TextAnimationKind.entries.forEach { kind ->
                            AssistChip(
                                onClick = { vm.commitTimelineEdit("Text Anim") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(textSpec = it.textSpec?.copy(inAnimation = kind)) } } },
                                label = { Text(kind.name) },
                                border = if (clip.textSpec?.inAnimation == kind) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }
                }
            }
        }

        EditorToolTab.VFX -> {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.addAdjustmentLayer() }) { Text("+ Adjustment Layer") }
                }
                Text("GPU Shader VFX (Tap to toggle)", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RenderCatalog.effects.forEach { fx ->
                        val active = clip?.effects?.any { it.effectId == fx.id } == true
                        AssistChip(
                            onClick = {
                                val target = clip ?: return@AssistChip
                                vm.commitTimelineEdit("Effect ${fx.name}") { p ->
                                    TimelineOperations.updateClip(p, target.id) { c ->
                                        val nextFx = if (active) c.effects.filterNot { it.effectId == fx.id }
                                        else c.effects + EffectInstance(UUID.randomUUID().toString(), fx.id, fx.name, true, 0.7f, fx.defaultParams)
                                        c.copy(effects = nextFx)
                                    }
                                }
                            },
                            label = { Text(fx.name) },
                            border = if (active) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                        )
                    }
                }
                if (clip != null) {
                    val firstFx = clip.effects.firstOrNull { it.enabled }
                    if (firstFx != null) {
                        Text("${firstFx.name} Intensity (${(firstFx.intensity * 100).toInt()}%)", style = MaterialTheme.typography.labelLarge)
                        Slider(value = firstFx.intensity, onValueChange = { inten ->
                            vm.commitTimelineEdit("FX Intensity", "tx_fxi_${clip.id}") { p ->
                                TimelineOperations.updateClip(p, clip.id) { c ->
                                    c.copy(effects = c.effects.map { if (it.id == firstFx.id) it.copy(intensity = inten) else it })
                                }
                            }
                        })
                    }
                }
                Text("Outgoing Clip Transitions", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RenderCatalog.transitions.forEach { tr ->
                        AssistChip(
                            onClick = {
                                val target = clip ?: return@AssistChip
                                vm.commitTimelineEdit("Transition ${tr.name}") { p ->
                                    TimelineOperations.updateClip(p, target.id) { c ->
                                        c.copy(transitionOut = TransitionInstance(UUID.randomUUID().toString(), tr.id, tr.name, 500_000L))
                                    }
                                }
                            },
                            label = { Text(tr.name) },
                            border = if (clip?.transitionOut?.transitionId == tr.id) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null
                        )
                    }
                }
                clip?.transitionOut?.let { trOut ->
                    Text("Transition Duration: ${trOut.durationUs / 1000} ms")
                    Slider(
                        value = (trOut.durationUs / 1_000_000f).coerceIn(0.2f, 2.5f),
                        valueRange = 0.2f..2.5f,
                        onValueChange = { sec ->
                            vm.commitTimelineEdit("Trans Duration", "tx_trd_${clip.id}") { p ->
                                TimelineOperations.updateClip(p, clip.id) { c -> c.copy(transitionOut = trOut.copy(durationUs = (sec * 1_000_000L).toLong())) }
                            }
                        }
                    )
                }
            }
        }

        EditorToolTab.COLOR -> {
            if (clip == null) {
                Text("Select any video, photo, or adjustment clip on the timeline to color grade.")
            } else {
                val g = clip.colorGrade
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Color Grading & 3D LUTs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { vm.saveColorGradeAsPreset("Grade ${clip.name.take(8)}", g) }) { Text("Save Preset") }
                    }
                    Text("Cinematic Looks", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        RenderCatalog.cinematicLooks.forEach { look ->
                            AssistChip(
                                onClick = { vm.commitTimelineEdit("Look ${look.name}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = look.grade) } } },
                                label = { Text(look.name) }
                            )
                        }
                    }
                    Text("3D .cube LUTs", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(onClick = { vm.commitTimelineEdit("Clear LUT") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(creativeLutId = null)) } } }, label = { Text("None") })
                        assets.luts.forEach { lut ->
                            AssistChip(
                                onClick = { vm.commitTimelineEdit("LUT $lut") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(creativeLutId = lut)) } } },
                                label = { Text(lut.substringBeforeLast('.')) },
                                border = if (g.creativeLutId == lut) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }
                    Text("Exposure (${"%.2f".format(g.exposureEv)} EV) • Contrast (${"%.2f".format(g.contrast)})")
                    Slider(value = g.exposureEv, valueRange = -2f..2f, onValueChange = { v ->
                        vm.commitTimelineEdit("Exposure", "tx_exp_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(exposureEv = v)) } }
                    })
                    Slider(value = g.contrast, valueRange = -0.6f..0.8f, onValueChange = { v ->
                        vm.commitTimelineEdit("Contrast", "tx_con_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(contrast = v)) } }
                    })
                    Text("Saturation (${"%.2f".format(g.saturation)}) • Temp (${"%.2f".format(g.temperature)})")
                    Slider(value = g.saturation, valueRange = -1f..1f, onValueChange = { v ->
                        vm.commitTimelineEdit("Saturation", "tx_sat_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(saturation = v)) } }
                    })
                    Slider(value = g.temperature, valueRange = -1f..1f, onValueChange = { v ->
                        vm.commitTimelineEdit("Temp", "tx_tmp_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(temperature = v)) } }
                    })
                    Text("3-Way Lift / Gamma / Gain Wheels", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        MotionixColorWheel("Lift", g.lift.r, g.lift.b, { x, y ->
                            vm.commitTimelineEdit("Lift Wheel", "tx_lift_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(lift = ColorWheelOffset(x * 0.25f, 0f, y * 0.25f))) } }
                        }, { vm.commitTimelineEdit("Reset Lift") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(lift = ColorWheelOffset())) } } })
                        MotionixColorWheel("Gamma", g.gammaWheel.r, g.gammaWheel.b, { x, y ->
                            vm.commitTimelineEdit("Gamma Wheel", "tx_gam_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(gammaWheel = ColorWheelOffset(x * 0.4f, 0f, y * 0.4f))) } }
                        }, { vm.commitTimelineEdit("Reset Gamma") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(gammaWheel = ColorWheelOffset())) } } })
                        MotionixColorWheel("Gain", g.gain.r, g.gain.b, { x, y ->
                            vm.commitTimelineEdit("Gain Wheel", "tx_gain_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(gain = ColorWheelOffset(x * 0.4f, 0f, y * 0.4f))) } }
                        }, { vm.commitTimelineEdit("Reset Gain") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(gain = ColorWheelOffset())) } } })
                    }
                    Text("Luma Curve", style = MaterialTheme.typography.labelLarge)
                    MotionixCurveEditorCanvas(
                        points = g.lumaCurve,
                        lineColor = MaterialTheme.colorScheme.primary,
                        onPointsChange = { pts ->
                            vm.commitTimelineEdit("Luma Curve", "tx_crv_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(colorGrade = g.copy(lumaCurve = pts)) } }
                        }
                    )
                }
            }
        }

        EditorToolTab.MASK -> {
            if (clip == null) {
                Text("Select a clip to apply Masks or Chroma Key.")
            } else {
                val ck = clip.chromaKey ?: ChromaKeySpec()
                val mask = clip.masks.firstOrNull()
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Spatial Masks", style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(onClick = { vm.commitTimelineEdit("Remove Mask") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(masks = emptyList()) } } }, label = { Text("None") })
                        listOf(MaskType.RECTANGLE, MaskType.CIRCLE, MaskType.LINEAR, MaskType.RADIAL).forEach { mt ->
                            AssistChip(
                                onClick = {
                                    vm.commitTimelineEdit("Mask ${mt.name}") { p ->
                                        TimelineOperations.updateClip(p, clip.id) { it.copy(masks = listOf(MaskShape("m1", mt))) }
                                    }
                                },
                                label = { Text(mt.name) },
                                border = if (mask?.type == mt) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }
                    if (mask != null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Mask Feather (${"%.2f".format(mask.feather)})")
                            AssistChip(
                                onClick = { vm.commitTimelineEdit("Invert Mask") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(masks = listOf(mask.copy(inverted = !mask.inverted))) } } },
                                label = { Text(if (mask.inverted) "Inverted" else "Invert") }
                            )
                        }
                        Slider(value = mask.feather, valueRange = 0f..0.4f, onValueChange = { f ->
                            vm.commitTimelineEdit("Feather", "tx_mf_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(masks = listOf(mask.copy(feather = f))) } }
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("YCbCr Chroma Key (Green Screen)")
                        Switch(checked = ck.enabled, onCheckedChange = { en ->
                            vm.commitTimelineEdit("Toggle Chroma Key") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(chromaKey = ck.copy(enabled = en)) } }
                        })
                    }
                    if (ck.enabled) {
                        Text("Similarity (${"%.2f".format(ck.similarity)}) • Spill Suppression (${"%.2f".format(ck.spillSuppression)})")
                        Slider(value = ck.similarity, valueRange = 0.05f..0.6f, onValueChange = { sim ->
                            vm.commitTimelineEdit("Chroma Sim", "tx_ck_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(chromaKey = ck.copy(similarity = sim)) } }
                        })
                        Slider(value = ck.spillSuppression, onValueChange = { sp ->
                            vm.commitTimelineEdit("Chroma Spill", "tx_sp_${clip.id}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(chromaKey = ck.copy(spillSuppression = sp)) } }
                        })
                    }
                }
            }
        }

        EditorToolTab.SPEED -> {
            if (clip == null) {
                Text("Select a clip for Speed Ramping & Keyframes.")
            } else {
                val localUs = (playheadUs - clip.timelineStartUs).coerceIn(0L, clip.timelineDurationUs)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Speed (${"%.2f".format(clip.speedConfig.constantSpeed)}x) • Frame Interpolation", style = MaterialTheme.typography.titleMedium)
                    Slider(
                        value = clip.speedConfig.constantSpeed,
                        valueRange = 0.25f..4.0f,
                        onValueChange = { spd ->
                            vm.commitTimelineEdit("Speed", "tx_spd_${clip.id}") { p ->
                                TimelineOperations.applySpeedConfig(p, clip.id, clip.speedConfig.copy(constantSpeed = spd, curvePoints = emptyList()))
                            }
                        }
                    )
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(onClick = {
                            vm.commitTimelineEdit("Hero Speed Ramp") { p ->
                                TimelineOperations.applySpeedConfig(
                                    p, clip.id,
                                    SpeedConfig(curvePoints = listOf(SpeedPoint(0f, 3.0f), SpeedPoint(0.45f, 0.3f), SpeedPoint(0.7f, 0.3f), SpeedPoint(1f, 2.5f)))
                                )
                            }
                        }, label = { Text("Hero Ramp Preset") })
                        FrameInterpolationMode.entries.forEach { mode ->
                            AssistChip(
                                onClick = { vm.commitTimelineEdit("Interp ${mode.name}") { p -> TimelineOperations.updateClip(p, clip.id) { it.copy(speedConfig = it.speedConfig.copy(interpolationMode = mode)) } } },
                                label = { Text(mode.name) },
                                border = if (clip.speedConfig.interpolationMode == mode) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }
                    Text("Add Keyframe at Playhead", style = MaterialTheme.typography.labelLarge)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            AnimatableProperty.POS_X to clip.transform.posX,
                            AnimatableProperty.SCALE_X to clip.transform.scaleX,
                            AnimatableProperty.ROTATION_DEG to clip.transform.rotationDeg,
                            AnimatableProperty.OPACITY to clip.opacity
                        ).forEach { (prop, curVal) ->
                            FilledTonalButton(onClick = {
                                vm.commitTimelineEdit("Keyframe ${prop.name}") { p ->
                                    TimelineOperations.updateClip(p, clip.id) { TimelineOperations.upsertKeyframe(it, prop, localUs, curVal) }
                                }
                            }) {
                                Icon(Icons.Rounded.Diamond, null, Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text(prop.name)
                            }
                        }
                    }
                }
            }
        }

        EditorToolTab.SHAPES -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add Vector Shapes & Motion Particles", style = MaterialTheme.typography.titleMedium)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VectorShapeKind.entries.forEach { sk ->
                        AssistChip(onClick = { vm.addVectorShape(sk) }, label = { Text("+ ${sk.name}") })
                    }
                }
                Text("Procedural Particle Overlays", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ParticleKind.entries.forEach { pk ->
                        AssistChip(onClick = { vm.addParticleOverlay(pk) }, label = { Text("+ ${pk.name}") })
                    }
                }
            }
        }

        EditorToolTab.AI -> {
            val aiMsg by vm.aiProcessingMessage.collectAsStateWithLifecycle()
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("On-Device Offline AI Tools", style = MaterialTheme.typography.titleMedium)
                aiMsg?.let { Text(it, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge) }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { vm.runBeatDetectionOnSelected() }) { Text("Beat Markers") }
                    Button(onClick = { vm.runSilenceDetectionOnSelected() }) { Text("Detect Silence") }
                    Button(onClick = { vm.runSceneDetectionOnSelected() }) { Text("Scene Cut Split") }
                    Button(onClick = { vm.runAutoReframeOnSelected() }) { Text("Smart Auto-Reframe") }
                }
            }
        }
    }
}
