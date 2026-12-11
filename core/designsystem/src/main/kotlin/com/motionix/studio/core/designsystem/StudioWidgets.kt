package com.motionix.studio.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.motionix.studio.core.projectmodel.CurvePoint
import com.motionix.studio.core.updater.AppUpdateInfo
import com.motionix.studio.core.updater.UpdateDownloadProgress
import kotlinx.coroutines.delay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val tokens = LocalMotionixTokens.current
    val shape = RoundedCornerShape(tokens.cardRadius)
    val border = BorderStroke(tokens.cardBorderWidth, tokens.cardBorder)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier,
            shape = shape,
            border = border,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) { content() }
    } else {
        Card(
            modifier = modifier,
            shape = shape,
            border = border,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) { content() }
    }
}

/**
 * Interactive 3-way color grading wheel (Lift / Gamma / Gain).
 */
@Composable
fun MotionixColorWheel(
    label: String,
    offsetX: Float,
    offsetY: Float,
    onOffsetChange: (Float, Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tokens = LocalMotionixTokens.current
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = modifier) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(116.dp)
                .clip(CircleShape)
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = { onReset() })
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        val radius = size.width / 2f
                        val nextX = (offsetX + dragAmount.x / radius).coerceIn(-1f, 1f)
                        val nextY = (offsetY + dragAmount.y / radius).coerceIn(-1f, 1f)
                        val mag = hypot(nextX, nextY)
                        if (mag > 1f) {
                            onOffsetChange(nextX / mag, nextY / mag)
                        } else {
                            onOffsetChange(nextX, nextY)
                        }
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                val sweep = Brush.sweepGradient(
                    colors = listOf(
                        Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red
                    ),
                    center = center
                )
                drawCircle(brush = sweep, radius = r)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.85f), Color.Transparent),
                        center = center,
                        radius = r
                    ),
                    radius = r
                )
                drawCircle(color = tokens.cardBorder, radius = r, style = Stroke(width = 2.dp.toPx()))
                // Crosshair
                drawLine(Color.Black.copy(alpha = 0.3f), Offset(center.x - r, center.y), Offset(center.x + r, center.y), 1f)
                drawLine(Color.Black.copy(alpha = 0.3f), Offset(center.x, center.y - r), Offset(center.x, center.y + r), 1f)
                // Puck
                val puck = Offset(center.x + offsetX * r * 0.85f, center.y + offsetY * r * 0.85f)
                drawCircle(Color.Black, radius = 8.dp.toPx(), center = puck)
                drawCircle(Color.White, radius = 6.dp.toPx(), center = puck, style = Stroke(width = 2.dp.toPx()))
            }
        }
        TextButton(onClick = onReset) {
            Text("Reset", style = MaterialTheme.typography.labelSmall)
        }
    }
}

/**
 * Interactive Spline Curve Canvas used for RGB/Luma Curves and Speed Ramp visualization.
 */
@Composable
fun MotionixCurveEditorCanvas(
    points: List<CurvePoint>,
    lineColor: Color,
    onPointsChange: (List<CurvePoint>) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
    val bgColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
    var activeIndex by remember { mutableStateOf<Int?>(null) }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .pointerInput(points) {
                detectTapGestures { tap ->
                    val nx = (tap.x / size.width).coerceIn(0.02f, 0.98f)
                    val ny = (1f - tap.y / size.height).coerceIn(0f, 1f)
                    val hit = points.indexOfFirst { p ->
                        hypot(p.x * size.width - tap.x, (1f - p.y) * size.height - tap.y) < 34f
                    }
                    if (hit < 0) {
                        val updated = (points + CurvePoint(nx, ny)).sortedBy { it.x }
                        onPointsChange(updated)
                    }
                }
            }
            .pointerInput(points) {
                detectDragGestures(
                    onDragStart = { start ->
                        activeIndex = points.indices.minByOrNull { idx ->
                            val p = points[idx]
                            hypot(p.x * size.width - start.x, (1f - p.y) * size.height - start.y)
                        }?.takeIf { idx ->
                            val p = points[idx]
                            hypot(p.x * size.width - start.x, (1f - p.y) * size.height - start.y) < 48f
                        }
                    },
                    onDragEnd = { activeIndex = null },
                    onDragCancel = { activeIndex = null }
                ) { change, _ ->
                    change.consume()
                    val idx = activeIndex ?: return@detectDragGestures
                    val nx = (change.position.x / size.width).coerceIn(0f, 1f)
                    val ny = (1f - change.position.y / size.height).coerceIn(0f, 1f)
                    val lockedX = when (idx) {
                        0 -> 0f
                        points.lastIndex -> 1f
                        else -> nx.coerceIn(points[idx - 1].x + 0.02f, points[idx + 1].x - 0.02f)
                    }
                    val mutable = points.toMutableList()
                    mutable[idx] = CurvePoint(lockedX, ny)
                    onPointsChange(mutable)
                }
            }
    ) {
        for (i in 1..3) {
            val x = size.width * (i / 4f)
            val y = size.height * (i / 4f)
            drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
        }
        drawLine(gridColor, Offset(0f, size.height), Offset(size.width, 0f), 1.5f)

        val sorted = points.sortedBy { it.x }
        if (sorted.size >= 2) {
            val path = Path().apply {
                moveTo(sorted.first().x * size.width, (1f - sorted.first().y) * size.height)
                for (i in 1 until sorted.size) {
                    val prev = sorted[i - 1]
                    val cur = sorted[i]
                    val cx = (prev.x + cur.x) * 0.5f * size.width
                    cubicTo(
                        cx, (1f - prev.y) * size.height,
                        cx, (1f - cur.y) * size.height,
                        cur.x * size.width, (1f - cur.y) * size.height
                    )
                }
            }
            drawPath(path, color = lineColor, style = Stroke(width = 3.dp.toPx()))
        }
        sorted.forEachIndexed { idx, pt ->
            val center = Offset(pt.x * size.width, (1f - pt.y) * size.height)
            drawCircle(Color.White, radius = if (idx == activeIndex) 7.dp.toPx() else 5.dp.toPx(), center = center)
            drawCircle(lineColor, radius = 3.dp.toPx(), center = center)
        }
    }
}

/**
 * Real-time GPU/Frame Luma Histogram & RGB Scope plot rendered on Compose Canvas.
 */
@Composable
fun MotionixScopePlot(
    lumaBins: FloatArray,
    redBins: FloatArray,
    greenBins: FloatArray,
    blueBins: FloatArray,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF0A0B0E))
    ) {
        val bins = lumaBins.size.coerceAtLeast(1)
        val stepW = size.width / bins.toFloat()

        fun drawChannel(values: FloatArray, color: Color) {
            if (values.isEmpty()) return
            val path = Path().apply {
                moveTo(0f, size.height)
                values.forEachIndexed { idx, v ->
                    val x = idx * stepW
                    val y = size.height * (1f - v.coerceIn(0f, 1f))
                    lineTo(x, y)
                }
                lineTo(size.width, size.height)
                close()
            }
            drawPath(path, color = color.copy(alpha = 0.25f))
            drawPath(path, color = color.copy(alpha = 0.85f), style = Stroke(1.4f))
        }

        drawChannel(redBins, Color(0xFFFF4D6D))
        drawChannel(greenBins, Color(0xFF34D399))
        drawChannel(blueBins, Color(0xFF60A5FA))
        drawChannel(lumaBins, Color.White.copy(alpha = 0.7f))
    }
}

/**
 * Animated In-App Update Popup with What's New checklist, live download progress, and direct APK install.
 */
@Composable
fun MotionixInAppUpdateDialog(
    updateInfo: AppUpdateInfo,
    downloadProgress: UpdateDownloadProgress?,
    needsInstallPermission: Boolean,
    onDownloadAndInstall: () -> Unit,
    onGrantInstallPermission: () -> Unit,
    onDismissLater: () -> Unit,
    onSkipVersion: () -> Unit
) {
    var visibleCount by remember(updateInfo.versionName) { mutableIntStateOf(0) }
    LaunchedEffect(updateInfo.versionName) {
        visibleCount = 0
        for (i in 1..updateInfo.whatsNewItems.size) {
            delay(85L)
            visibleCount = i
        }
    }

    AlertDialog(
        onDismissRequest = {
            if (downloadProgress !is UpdateDownloadProgress.Downloading) onDismissLater()
        },
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Column {
                Text(
                    "MOTIONIX Update v${updateInfo.versionName}",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                val mbText = if (updateInfo.sizeBytes > 0L) {
                    " • ${"%.1f".format(updateInfo.sizeBytes / (1024.0 * 1024.0))} MB"
                } else ""
                Text(
                    "In-App Direct Release (${updateInfo.sourceChannel})$mbText",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("What's New", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        if (updateInfo.whatsNewItems.isEmpty()) {
                            Text(updateInfo.summaryText.ifBlank { "Performance upgrades, bug fixes, and new studio tools." }, style = MaterialTheme.typography.bodyMedium)
                        } else {
                            updateInfo.whatsNewItems.forEachIndexed { idx, line ->
                                AnimatedVisibility(
                                    visible = idx < visibleCount,
                                    enter = fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 2 }
                                ) {
                                    Row(verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(
                                            Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier
                                                .padding(top = 2.dp)
                                                .size(15.dp)
                                        )
                                        Text(line, style = MaterialTheme.typography.bodyMedium)
                                    }
                                }
                            }
                        }
                    }
                }

                when (downloadProgress) {
                    is UpdateDownloadProgress.Starting -> {
                        Text("Connecting to release package...", style = MaterialTheme.typography.labelLarge)
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    is UpdateDownloadProgress.Downloading -> {
                        val dlMb = downloadProgress.bytesRead / (1024.0 * 1024.0)
                        val totMb = downloadProgress.totalBytes / (1024.0 * 1024.0)
                        Text(
                            if (downloadProgress.totalBytes > 0)
                                "Downloading inside app: ${downloadProgress.percent}% (${"%.1f".format(dlMb)} / ${"%.1f".format(totMb)} MB)"
                            else
                                "Downloading: ${"%.1f".format(dlMb)} MB",
                            style = MaterialTheme.typography.labelLarge
                        )
                        LinearProgressIndicator(
                            progress = { (downloadProgress.percent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    is UpdateDownloadProgress.ReadyToInstall -> {
                        Text(
                            "Package ready! Launching in-app Android installer...",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    is UpdateDownloadProgress.Failed -> {
                        Text(
                            downloadProgress.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    null -> Unit
                }
            }
        },
        confirmButton = {
            if (needsInstallPermission) {
                Button(onClick = onGrantInstallPermission) {
                    Text("Allow App Install")
                }
            } else {
                Button(
                    onClick = onDownloadAndInstall,
                    enabled = downloadProgress !is UpdateDownloadProgress.Downloading
                ) {
                    Icon(Icons.Rounded.Download, null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (downloadProgress is UpdateDownloadProgress.ReadyToInstall) "Install Now" else "Update Inside App")
                }
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onSkipVersion, enabled = downloadProgress !is UpdateDownloadProgress.Downloading) {
                    Text("Skip")
                }
                OutlinedButton(onClick = onDismissLater, enabled = downloadProgress !is UpdateDownloadProgress.Downloading) {
                    Text("Later")
                }
            }
        }
    )
}
