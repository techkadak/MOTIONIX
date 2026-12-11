package com.motionix.studio.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DeveloperBoard
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motionix.studio.BuildConfig
import com.motionix.studio.core.auth.AuthUiState
import com.motionix.studio.core.designsystem.MotionixThemeCatalog
import com.motionix.studio.core.designsystem.StudioCard
import com.motionix.studio.core.storage.MotionixThemeId
import com.motionix.studio.core.storage.NavBarStyle
import com.motionix.studio.ui.MotionixViewModel

@Composable
fun SettingsAndAboutScreen(vm: MotionixViewModel) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val storage by vm.storageStats.collectAsStateWithLifecycle()
    val hw by vm.hardwareReport.collectAsStateWithLifecycle()
    val updateMsg by vm.updateStatusMessage.collectAsStateWithLifecycle()
    val authState by vm.authState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    var emailInput by remember { mutableStateOf("") }
    var passInput by remember { mutableStateOf("") }
    var showDiagnostics by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. In-App Self-Updater Section
        item {
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.SystemUpdate, null, tint = MaterialTheme.colorScheme.primary)
                        Text("In-App Software Updates", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Installed: v${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE}) • Direct in-app APK updater enabled",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Auto-check updates on launch", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = prefs.autoCheckUpdates, onCheckedChange = { vm.setAutoUpdate(it) })
                    }
                    updateMsg?.let { msg ->
                        Text(msg, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
                    }
                    Button(onClick = { vm.checkForUpdates(manual = true) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Check for Updates Inside App")
                    }
                }
            }
        }

        // 2. 15 Full UI Themes Picker (Changes Colors, Typography/Fonts, Borders & Radii)
        item {
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Palette, null, tint = MaterialTheme.colorScheme.primary)
                        Text("15 Full Studio UI Themes (Look + Fonts)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "Switches full app color palette, typography font family, card geometry, borders & timeline accents instantly.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(MotionixThemeId.entries) { theme ->
                            val spec = remember(theme) { MotionixThemeCatalog.specFor(theme) }
                            val selected = prefs.themeId == theme
                            Surface(
                                shape = RoundedCornerShape(spec.cardRadius),
                                color = spec.colorScheme.surface,
                                border = BorderStroke(
                                    if (selected) 2.5.dp else 1.dp,
                                    if (selected) spec.colorScheme.primary else spec.cardBorder
                                ),
                                modifier = Modifier
                                    .width(164.dp)
                                    .clickable { vm.selectTheme(theme) }
                            ) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Box(Modifier.size(16.dp).clip(CircleShape).background(spec.colorScheme.primary))
                                        Box(Modifier.size(16.dp).clip(CircleShape).background(spec.colorScheme.secondary))
                                        Box(Modifier.size(16.dp).clip(CircleShape).background(spec.colorScheme.background))
                                        Spacer(Modifier.weight(1f))
                                        if (selected) Icon(Icons.Rounded.CheckCircle, null, tint = spec.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    }
                                    Text(theme.displayName, color = spec.colorScheme.onSurface, fontWeight = FontWeight.Bold, maxLines = 1)
                                    Text(theme.subtitle, color = spec.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 2)
                                    Text("Font: ${theme.fontAsset.substringBefore('-')}", color = spec.colorScheme.secondary, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }

                    Text("Navigation Bar Style", style = MaterialTheme.typography.titleMedium)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NavBarStyle.entries) { navStyle ->
                            AssistChip(
                                onClick = { vm.selectNavBarStyle(navStyle) },
                                label = { Text(navStyle.displayName) },
                                border = if (prefs.navBarStyle == navStyle) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                            )
                        }
                    }
                }
            }
        }

        // 3. Workspace, Color Isolation, Haptics & Language
        item {
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Workspace & Editing Preferences", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Color-Accurate Neutral Preview Surround", style = MaterialTheme.typography.bodyLarge)
                            Text("Keeps viewport backdrop #0D0D0F under Neon/Cyberpunk themes", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = prefs.keepPreviewSurroundNeutral, onCheckedChange = { vm.setNeutralPreview(it) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Haptic Magnetic Snap Feedback", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = prefs.hapticSnapEnabled, onCheckedChange = { vm.setHapticSnap(it) })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Left-Handed Studio Controls", style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = prefs.leftHandedMode, onCheckedChange = { vm.setLeftHanded(it) })
                    }
                    Text("Timeline Track Height (${(prefs.timelineTrackScale * 100).toInt()}%)", style = MaterialTheme.typography.bodyMedium)
                    Slider(value = prefs.timelineTrackScale, onValueChange = { vm.setTrackScale(it) }, valueRange = 0.75f..1.5f)
                }
            }
        }

        // 4. Storage & Safe Cache Manager
        item {
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Storage & Cache Manager", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    val thumbMb = storage.thumbnailBytes / (1024.0 * 1024.0)
                    val proxyMb = storage.proxyBytes / (1024.0 * 1024.0)
                    val autoMb = storage.autosaveBytes / (1024.0 * 1024.0)
                    val freeGb = storage.availableDeviceBytes / (1024.0 * 1024.0 * 1024.0)
                    Text("Thumbnails & Peaks: ${"%.2f".format(thumbMb)} MB | Proxies: ${"%.2f".format(proxyMb)} MB")
                    Text("Autosave Journals: ${"%.2f".format(autoMb)} MB | Device Free: ${"%.2f".format(freeGb)} GB")
                    OutlinedButton(onClick = { vm.clearCaches() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Clear Generated Cache (Keeps Original Media Safe)")
                    }
                }
            }
        }

        // 5. Account & Firebase Auth (Local Guest Mode by default)
        item {
            val authCfg = vm.getAuthConfigStatus()
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AccountCircle, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Account & Optional Cloud Auth", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Text(authCfg.statusDetail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                    if (authState is AuthUiState.Guest) {
                        OutlinedTextField(value = emailInput, onValueChange = { emailInput = it }, label = { Text("Email (Optional Phase 11)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = passInput, onValueChange = { passInput = it }, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        FilledTonalButton(onClick = { vm.signInEmail(emailInput, passInput) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Sign In (Requires Phase 11 Firebase Config)")
                        }
                    } else {
                        Button(onClick = { vm.signOut() }) { Text("Sign Out (Keep Local Projects)") }
                    }
                }
            }
        }

        // 6. Hardware Codec & Device Diagnostics
        item {
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DeveloperBoard, null, tint = MaterialTheme.colorScheme.primary)
                            Text("Hardware & Codec Diagnostics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { showDiagnostics = !showDiagnostics }) {
                            Text(if (showDiagnostics) "Hide" else "Inspect")
                        }
                    }
                    Text("${hw.deviceModel} • Android API ${hw.androidApi}", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "H.264 HW: ${hw.supportsH264Hardware} • HEVC HW: ${hw.supportsHevcHardware} • AV1 HW: ${hw.supportsAv1Hardware} • 4K30: ${hw.supports4k30} • 4K60: ${hw.supports4k60}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    if (showDiagnostics) {
                        hw.encoders.take(8).forEach { enc ->
                            Text(
                                "• ${enc.codecName} (${enc.mimeType}) max ${enc.maxWidth}x${enc.maxHeight} hw=${enc.isHardwareAccelerated}",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }

        // 7. About MOTIONIX & Creator Credit (Rohit Saini)
        item {
            StudioCard(Modifier.fillMaxWidth()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.08f)
                                )
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.Info, null, tint = MaterialTheme.colorScheme.primary)
                        Text("About MOTIONIX", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(Icons.Rounded.Favorite, null, tint = Color(0xFFFF4D6D), modifier = Modifier.size(28.dp))
                            Column {
                                Text("Created & Visioned by Rohit Saini", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                                Text(
                                    "Founder & Creator — Tech Kadak / MOTIONIX Studio",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Security, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                        Text(
                            "License: Apache License 2.0 • 100% Free, Zero Watermarks, Offline-First Privacy",
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/techkadak/MOTIONIX")))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.OpenInNew, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Source Repository (github.com/techkadak/MOTIONIX)")
                    }
                }
            }
        }
    }
}
