package com.motionix.studio.ui.screens

import android.content.Intent
import android.media.MediaFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motionix.studio.core.common.TimeFormatters
import com.motionix.studio.core.designsystem.StudioCard
import com.motionix.studio.core.projectmodel.AspectRatioPreset
import com.motionix.studio.core.projectmodel.ExportPreset
import com.motionix.studio.core.projectmodel.TextLayerSpec
import com.motionix.studio.engine.rendering.ExportProgressState
import com.motionix.studio.ui.MotionixViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PhotoEditorScreen(
    vm: MotionixViewModel,
    onBack: () -> Unit
) {
    val photo by vm.photoState.collectAsStateWithLifecycle()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.loadPhotoUri(uri)
    }

    var textDraft by remember { mutableStateOf(photo.textOverlay?.text ?: "") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Photo & Thumbnail Editor") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                },
                actions = {
                    TextButton(onClick = { vm.exportEditedPhoto(asPng = true) }, enabled = photo.previewBitmap != null) {
                        Text("PNG")
                    }
                    Button(
                        onClick = { vm.exportEditedPhoto(asPng = false) },
                        enabled = photo.previewBitmap != null,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Save, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save JPG")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(280.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                val bmp = photo.previewBitmap
                if (bmp == null) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(44.dp))
                        Text("Import a photo or video cover frame")
                        Button(onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Text("Choose Photo")
                        }
                    }
                } else {
                    val b = photo.colorGrade.brightness * 80f
                    val c = 1f + photo.colorGrade.contrast
                    val s = 1f + photo.colorGrade.saturation
                    val matrix = ColorMatrix().apply {
                        setToSaturation(s.coerceAtLeast(0f))
                        val scaleTranslate = floatArrayOf(
                            c, 0f, 0f, 0f, b,
                            0f, c, 0f, 0f, b,
                            0f, 0f, c, 0f, b,
                            0f, 0f, 0f, 1f, 0f
                        )
                        timesAssign(ColorMatrix(scaleTranslate))
                    }
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Photo Canvas",
                        contentScale = ContentScale.Fit,
                        colorFilter = ColorFilter.colorMatrix(matrix),
                        modifier = Modifier.fillMaxSize()
                    )
                    if (photo.textOverlay != null) {
                        Text(
                            photo.textOverlay!!.text,
                            style = MaterialTheme.typography.headlineLarge,
                            color = androidx.compose.ui.graphics.Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            photo.exportMessage?.let { msg ->
                StudioCard(Modifier.fillMaxWidth()) {
                    Text(msg, modifier = Modifier.padding(12.dp), color = MaterialTheme.colorScheme.secondary)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                    Text("Change Photo")
                }
                FilledTonalButton(onClick = { vm.applyPhotoCutoutMatte() }, enabled = photo.previewBitmap != null) {
                    Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI Cutout Matte")
                }
            }

            Text("Thumbnail Text Overlay", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = textDraft,
                onValueChange = { txt ->
                    textDraft = txt
                    vm.updatePhotoState {
                        it.copy(textOverlay = if (txt.isBlank()) null else TextLayerSpec(text = txt, fontSizeSp = 48f))
                    }
                },
                placeholder = { Text("Add bold YouTube/Reels thumbnail title...") },
                modifier = Modifier.fillMaxWidth()
            )

            Text("Contrast (${"%.2f".format(photo.colorGrade.contrast)}) • Saturation (${"%.2f".format(photo.colorGrade.saturation)})")
            Slider(
                value = photo.colorGrade.contrast,
                valueRange = -0.5f..0.8f,
                onValueChange = { v -> vm.updatePhotoState { it.copy(colorGrade = it.colorGrade.copy(contrast = v)) } }
            )
            Slider(
                value = photo.colorGrade.saturation,
                valueRange = -1f..1f,
                onValueChange = { v -> vm.updatePhotoState { it.copy(colorGrade = it.colorGrade.copy(saturation = v)) } }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportScreen(
    vm: MotionixViewModel,
    onBack: () -> Unit
) {
    val project by vm.activeProject.collectAsStateWithLifecycle()
    val hw by vm.hardwareReport.collectAsStateWithLifecycle()
    val storage by vm.storageStats.collectAsStateWithLifecycle()
    val exportState by vm.exportProgress.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var selectedHeight by remember { mutableIntStateOf(1080) }
    var selectedFps by remember { mutableIntStateOf(30) }
    var selectedCodec by remember { mutableStateOf(MediaFormat.MIMETYPE_VIDEO_AVC) }
    var bitrateMbps by remember { mutableIntStateOf(16) }

    val aspect = (project.settings.width.toFloat() / project.settings.height.coerceAtLeast(1)).coerceIn(0.4f, 2.4f)
    val exportW = ((selectedHeight * aspect).toInt() / 2) * 2
    val exportH = (selectedHeight / 2) * 2

    val preset = ExportPreset(
        name = "${exportH}p ${selectedFps}fps",
        width = exportW,
        height = exportH,
        fps = selectedFps,
        codecMime = selectedCodec,
        videoBitrateBps = bitrateMbps * 1_000_000,
        audioBitrateBps = 192_000
    )
    val estBytes = vm.estimateExportSizeBytes(preset)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Export Studio Render") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Target Output: ${exportW}x${exportH} @ ${selectedFps} FPS • No Watermark", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Duration: ${TimeFormatters.formatDuration(project.totalDurationUs)} • Est. Size: ${"%.1f".format(estBytes / (1024.0 * 1024.0))} MB (Free: ${"%.1f".format(storage.availableDeviceBytes / (1024.0 * 1024.0 * 1024.0))} GB)",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            Text("Resolution (Hardware-Probed)", style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(480 to true, 720 to true, 1080 to true, 1440 to hw.supports4k30, 2160 to hw.supports4k30).forEach { (h, supported) ->
                    AssistChip(
                        onClick = { if (supported) selectedHeight = h },
                        enabled = supported,
                        label = { Text(if (h == 2160) "4K (2160p)" else "${h}p") },
                        border = if (selectedHeight == h) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                    )
                }
            }
            if (!hw.supports4k30) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                    Text("4K hardware encoder unavailable on ${hw.deviceModel}; capped safely to supported HD tiers.", style = MaterialTheme.typography.labelSmall)
                }
            }

            Text("Framerate", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(24, 30, 60).forEach { fps ->
                    val ok = if (fps == 60 && selectedHeight == 2160) hw.supports4k60 else true
                    AssistChip(
                        onClick = { if (ok) selectedFps = fps },
                        enabled = ok,
                        label = { Text("$fps FPS") },
                        border = if (selectedFps == fps) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                    )
                }
            }

            Text("Codec (Hardware Probed)", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { selectedCodec = MediaFormat.MIMETYPE_VIDEO_AVC },
                    label = { Text("H.264 (AVC)") },
                    border = if (selectedCodec == MediaFormat.MIMETYPE_VIDEO_AVC) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                )
                AssistChip(
                    onClick = { if (hw.supportsHevcHardware) selectedCodec = MediaFormat.MIMETYPE_VIDEO_HEVC },
                    enabled = hw.supportsHevcHardware,
                    label = { Text("H.265 (HEVC)") },
                    border = if (selectedCodec == MediaFormat.MIMETYPE_VIDEO_HEVC) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                )
                AssistChip(
                    onClick = { if (hw.supportsAv1Hardware) selectedCodec = "video/av01" },
                    enabled = hw.supportsAv1Hardware,
                    label = { Text("AV1") },
                    border = if (selectedCodec == "video/av01") BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                )
            }

            Text("Video Bitrate: $bitrateMbps Mbps")
            Slider(value = bitrateMbps.toFloat(), valueRange = 4f..60f, onValueChange = { bitrateMbps = it.toInt() })

            when (val st = exportState) {
                is ExportProgressState.Preparing -> {
                    Text(st.stageLabel, style = MaterialTheme.typography.labelLarge)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { vm.cancelExport() }, modifier = Modifier.fillMaxWidth()) { Text("Cancel Export") }
                }
                is ExportProgressState.Rendering -> {
                    Text("Rendering frame ${st.currentFrame}/${st.totalFrames} (${st.percent}%)", style = MaterialTheme.typography.labelLarge)
                    LinearProgressIndicator(progress = { st.percent / 100f }, modifier = Modifier.fillMaxWidth())
                    OutlinedButton(onClick = { vm.cancelExport() }, modifier = Modifier.fillMaxWidth()) { Text("Cancel Export") }
                }
                is ExportProgressState.Muxing -> {
                    Text(st.stageLabel, style = MaterialTheme.typography.labelLarge)
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                is ExportProgressState.Completed -> {
                    StudioCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.secondary)
                                Text("Export Validated & Saved!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                "${st.displayPath} • ${"%.2f".format(st.fileSizeBytes / (1024.0 * 1024.0))} MB • Verified ${st.verifiedDurationMs / 1000.0}s",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Button(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(st.outputUri, "video/mp4")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Play Exported Video")
                            }
                        }
                    }
                }
                is ExportProgressState.Failed -> {
                    StudioCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("Export Error [${st.error.code}]", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                            Text(st.error.message, style = MaterialTheme.typography.bodyMedium)
                            Button(onClick = { vm.startExport(preset) }) { Text("Retry") }
                        }
                    }
                }
                null -> {
                    Button(
                        onClick = { vm.startExport(preset) },
                        enabled = project.totalDurationUs > 0L,
                        modifier = Modifier.fillMaxWidth().height(52.dp)
                    ) {
                        Text(if (project.totalDurationUs > 0L) "Export Playable Video" else "Add Media Before Exporting")
                    }
                }
            }
        }
    }
}

@Composable
fun OnboardingScreen(
    onStartSample: () -> Unit,
    onContinueToApp: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Spacer(Modifier.height(24.dp))
            Text("Welcome to MOTIONIX", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.ExtraBold)
            Text(
                "A free, watermark-free, offline-first Android video editing, VFX, motion graphics, audio & AI studio.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("• 100% Local-First Privacy: No account or internet needed to edit & export.", style = MaterialTheme.typography.bodyMedium)
                    Text("• 15 Full Studio UI Themes: From Cyberpunk 2099 to AMOLED & Paper Ink.", style = MaterialTheme.typography.bodyMedium)
                    Text("• OpenGL ES 3.0+ GPU Shaders, 3D LUTs, Multitrack Audio DSP & Hardware 4K Export.", style = MaterialTheme.typography.bodyMedium)
                    Text("• Direct In-App Self-Updates: Never hunt outside for APK releases.", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onStartSample, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text("Explore Sample Showcase Project")
            }
            OutlinedButton(onClick = onContinueToApp, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                Text("Skip to Studio Dashboard")
            }
        }
    }
}
