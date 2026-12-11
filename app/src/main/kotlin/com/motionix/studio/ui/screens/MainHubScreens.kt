package com.motionix.studio.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motionix.studio.core.auth.AuthUiState
import com.motionix.studio.core.common.TimeFormatters
import com.motionix.studio.core.designsystem.LocalMotionixTokens
import com.motionix.studio.core.designsystem.StudioCard
import com.motionix.studio.core.projectmodel.AspectRatioPreset
import com.motionix.studio.core.projectmodel.MediaType
import com.motionix.studio.core.projectmodel.Project
import com.motionix.studio.core.storage.NavBarStyle
import com.motionix.studio.engine.rendering.RenderCatalog
import com.motionix.studio.ui.MotionixViewModel

enum class MainNavTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    PROJECTS("Projects", Icons.Rounded.Folder),
    TEMPLATES("Templates", Icons.Rounded.Layers),
    ASSETS("Effects", Icons.Rounded.AutoFixHigh),
    AI_STUDIO("AI Studio", Icons.Rounded.AutoAwesome),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainHubScaffold(
    vm: MotionixViewModel,
    isExpandedWidth: Boolean,
    selectedTab: MainNavTab,
    onSelectTab: (MainNavTab) -> Unit,
    onOpenEditor: () -> Unit,
    onOpenPhotoEditor: () -> Unit
) {
    val prefs by vm.preferences.collectAsStateWithLifecycle()
    val tokens = LocalMotionixTokens.current
    var showNewProjectDialog by remember { mutableStateOf(false) }

    val quickVideoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(12)
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.createNewVideoProject("Quick Edit ${System.currentTimeMillis() % 1000}", AspectRatioPreset.PORTRAIT_9_16)
            vm.importMediaUris(uris)
            onOpenEditor()
        }
    }

    if (showNewProjectDialog) {
        NewProjectDialog(
            onDismiss = { showNewProjectDialog = false },
            onCreate = { title, ratio, fps ->
                vm.createNewVideoProject(title, ratio, fps)
                showNewProjectDialog = false
                onOpenEditor()
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary)
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("M", fontWeight = FontWeight.ExtraBold, color = MaterialTheme.colorScheme.onPrimary)
                        }
                        Column {
                            Text(
                                if (tokens.uppercaseHeadlines) "MOTIONIX" else "MOTIONIX Studio",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "${prefs.themeId.displayName} • Offline Ready",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                },
                actions = {
                    Button(
                        onClick = { showNewProjectDialog = true },
                        modifier = Modifier.padding(end = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Add, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("New")
                    }
                }
            )
        },
        bottomBar = {
            if (!isExpandedWidth) {
                MotionixAdaptiveNavBar(
                    style = prefs.navBarStyle,
                    selectedTab = selectedTab,
                    onSelectTab = onSelectTab
                )
            }
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isExpandedWidth) {
                NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                    MainNavTab.entries.forEach { tab ->
                        NavigationRailItem(
                            selected = selectedTab == tab,
                            onClick = { onSelectTab(tab) },
                            icon = { Icon(tab.icon, tab.label) },
                            label = { Text(tab.label, maxLines = 1) }
                        )
                    }
                }
            }

            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                when (selectedTab) {
                    MainNavTab.HOME -> HomeScreen(
                        vm = vm,
                        onNewVideoProject = { showNewProjectDialog = true },
                        onNewPhotoProject = onOpenPhotoEditor,
                        onQuickEdit = {
                            quickVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        },
                        onOpenEditor = onOpenEditor,
                        onOpenTab = onSelectTab
                    )
                    MainNavTab.PROJECTS -> ProjectsScreen(
                        vm = vm,
                        onNewProject = { showNewProjectDialog = true },
                        onOpenEditor = onOpenEditor
                    )
                    MainNavTab.TEMPLATES -> TemplatesScreen(
                        vm = vm,
                        onOpenEditor = onOpenEditor
                    )
                    MainNavTab.ASSETS -> EffectsAndAssetsScreen(vm = vm)
                    MainNavTab.AI_STUDIO -> AiStudioHubScreen(vm = vm, onOpenEditor = onOpenEditor)
                    MainNavTab.SETTINGS -> SettingsAndAboutScreen(vm = vm)
                }
            }
        }
    }
}

@Composable
private fun MotionixAdaptiveNavBar(
    style: NavBarStyle,
    selectedTab: MainNavTab,
    onSelectTab: (MainNavTab) -> Unit
) {
    val tokens = LocalMotionixTokens.current
    when (style) {
        NavBarStyle.FLOATING_PILL, NavBarStyle.GLASS_CAPSULE, NavBarStyle.NEON_GLOW -> {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                shape = RoundedCornerShape(if (style == NavBarStyle.GLASS_CAPSULE) 32.dp else 22.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (style == NavBarStyle.GLASS_CAPSULE) 0.9f else 1f),
                border = BorderStroke(
                    if (style == NavBarStyle.NEON_GLOW) 1.5.dp else tokens.cardBorderWidth,
                    if (style == NavBarStyle.NEON_GLOW) MaterialTheme.colorScheme.primary else tokens.cardBorder
                ),
                tonalElevation = 6.dp
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MainNavTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        Column(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface.copy(alpha = 0f))
                                .clickable { onSelectTab(tab) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                tab.icon,
                                contentDescription = tab.label,
                                tint = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        NavBarStyle.COMPACT_ICON -> {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                MainNavTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selectedTab,
                        onClick = { onSelectTab(tab) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) }
                    )
                }
            }
        }
        NavBarStyle.MATERIAL_BAR -> {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                MainNavTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == selectedTab,
                        onClick = { onSelectTab(tab) },
                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                        label = { Text(tab.label, maxLines = 1) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeScreen(
    vm: MotionixViewModel,
    onNewVideoProject: () -> Unit,
    onNewPhotoProject: () -> Unit,
    onQuickEdit: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenTab: (MainNavTab) -> Unit
) {
    val projects by vm.projects.collectAsStateWithLifecycle()
    val assets by vm.assets.collectAsStateWithLifecycle()
    val storage by vm.storageStats.collectAsStateWithLifecycle()
    val auth by vm.authState.collectAsStateWithLifecycle()
    val presets by vm.presets.collectAsStateWithLifecycle()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Create Without Limits", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "Free, watermark-free, offline-first video editing, VFX, motion graphics, color grading & AI studio.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(onClick = onNewVideoProject, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.MovieCreation, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("New Video")
                        }
                        FilledTonalButton(onClick = onNewPhotoProject, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.PhotoLibrary, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Photo Editor")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = onQuickEdit, modifier = Modifier.weight(1f)) {
                            Text("Quick Edit Media")
                        }
                        OutlinedButton(
                            onClick = {
                                vm.createSampleShowcaseProject()
                                onOpenEditor()
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sample Project")
                        }
                    }
                }
            }
        }

        // Quick Shortcuts Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AssistChip(
                    onClick = { onOpenTab(MainNavTab.AI_STUDIO) },
                    label = { Text("Auto Captions & AI") },
                    leadingIcon = { Icon(Icons.Rounded.Subtitles, null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { onOpenTab(MainNavTab.TEMPLATES) },
                    label = { Text("Templates (${assets.templates.size})") },
                    leadingIcon = { Icon(Icons.Rounded.Layers, null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { onOpenTab(MainNavTab.ASSETS) },
                    label = { Text("Effects & LUTs (${assets.luts.size})") },
                    leadingIcon = { Icon(Icons.Rounded.AutoFixHigh, null, Modifier.size(16.dp)) }
                )
                AssistChip(
                    onClick = { onOpenTab(MainNavTab.SETTINGS) },
                    label = { Text("15 UI Themes") },
                    leadingIcon = { Icon(Icons.Rounded.Palette, null, Modifier.size(16.dp)) }
                )
            }
        }

        // Recent Projects
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Recent Projects (${projects.size})", style = MaterialTheme.typography.titleLarge)
                TextButton(onClick = { onOpenTab(MainNavTab.PROJECTS) }) { Text("View All") }
            }
        }

        if (projects.isEmpty()) {
            item {
                StudioCard(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("No projects saved yet", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Tap 'New Video' to pick clips or 'Sample Project' to explore timeline, VFX, particles & animated typography immediately.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(projects.take(6), key = { it.id }) { proj ->
                        StudioCard(
                            onClick = {
                                vm.openExistingProject(proj.id)
                                onOpenEditor()
                            },
                            modifier = Modifier.width(210.dp)
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(proj.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${proj.settings.aspectRatio.label} • ${proj.settings.fps.toInt()}fps • ${TimeFormatters.formatDuration(proj.totalDurationUs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                Text("${proj.tracks.sumOf { it.clips.size }} clips", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }

        // Favorite Presets + Storage & Account Status
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StudioCard(modifier = Modifier.weight(1f), onClick = { onOpenTab(MainNavTab.SETTINGS) }) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Storage & Cache", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Cache: ${"%.1f".format(storage.totalCacheBytes / (1024.0 * 1024.0))} MB",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "Free: ${"%.1f".format(storage.availableDeviceBytes / (1024.0 * 1024.0 * 1024.0))} GB",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                StudioCard(modifier = Modifier.weight(1f), onClick = { onOpenTab(MainNavTab.SETTINGS) }) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Workspace Mode", style = MaterialTheme.typography.titleMedium)
                        val modeLabel = when (auth) {
                            is AuthUiState.Guest -> "Local Guest"
                            is AuthUiState.Authenticated -> (auth as AuthUiState.Authenticated).user.displayName
                        }
                        Text(modeLabel, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
                        Text("Saved Presets: ${presets.size}", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ProjectsScreen(
    vm: MotionixViewModel,
    onNewProject: () -> Unit,
    onOpenEditor: () -> Unit
) {
    val projects by vm.projects.collectAsStateWithLifecycle()
    var search by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<Project?>(null) }
    var packageTarget by remember { mutableStateOf<Project?>(null) }

    val importPackageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importProjectPackage(uri)
    }
    val exportPackageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val target = packageTarget
        if (uri != null && target != null) {
            vm.exportProjectPackage(target, uri, includeMedia = false)
        }
        packageTarget = null
    }

    renameTarget?.let { target ->
        var text by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = { vm.renameProject(target, text); renameTarget = null }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    val filtered = projects.filter { it.title.contains(search, ignoreCase = true) }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search projects...") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { importPackageLauncher.launch(arrayOf("application/zip", "*/*")) }) {
                Text("Import .mnx")
            }
        }

        if (filtered.isEmpty()) {
            StudioCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("No projects match", style = MaterialTheme.typography.titleMedium)
                    Button(onClick = onNewProject) { Text("Create New Project") }
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { proj ->
                    val missingCount = proj.assets.values.count { it.isMissing }
                    StudioCard(
                        onClick = {
                            vm.openExistingProject(proj.id)
                            onOpenEditor()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(proj.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "${proj.settings.width}x${proj.settings.height} • ${proj.settings.fps.toInt()}fps • ${TimeFormatters.formatDuration(proj.totalDurationUs)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                                if (missingCount > 0) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Icon(Icons.Rounded.Warning, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                        Text("$missingCount missing source file(s) — open to relink", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                            Row {
                                IconButton(onClick = { renameTarget = proj }) {
                                    Icon(Icons.Rounded.DriveFileRenameOutline, "Rename")
                                }
                                IconButton(onClick = { vm.duplicateProject(proj) }) {
                                    Icon(Icons.Rounded.ContentCopy, "Duplicate")
                                }
                                IconButton(onClick = {
                                    packageTarget = proj
                                    exportPackageLauncher.launch("${proj.title.replace(" ", "_")}.motionix.zip")
                                }) {
                                    Icon(Icons.Rounded.VideoFile, "Export Package")
                                }
                                IconButton(onClick = { vm.deleteProject(proj.id) }) {
                                    Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TemplatesScreen(vm: MotionixViewModel, onOpenEditor: () -> Unit) {
    val assets by vm.assets.collectAsStateWithLifecycle()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(230.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(assets.templates, key = { it.id }) { tpl ->
            StudioCard(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tpl.category, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                    Text(tpl.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${tpl.project.settings.aspectRatio.label} • ${tpl.slots.size} Replaceable Slots • ${tpl.license}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            vm.applyTemplate(tpl)
                            onOpenEditor()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Use Editable Template")
                    }
                }
            }
        }
    }
}

@Composable
private fun EffectsAndAssetsScreen(vm: MotionixViewModel) {
    val assets by vm.assets.collectAsStateWithLifecycle()
    var subTab by remember { mutableIntStateOf(0) }
    val lutImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importCustomLut(uri)
    }

    Column(Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = subTab) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("VFX (${RenderCatalog.effects.size})") })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("LUTs (${assets.luts.size})") })
            Tab(selected = subTab == 2, onClick = { subTab = 2 }, text = { Text("Fonts (${assets.fonts.size})") })
            Tab(selected = subTab == 3, onClick = { subTab = 3 }, text = { Text("SFX (${assets.sfx.size})") })
        }
        LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (subTab) {
                0 -> items(RenderCatalog.effects) { fx ->
                    StudioCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp)) {
                            Text("${fx.name} • ${fx.category}", style = MaterialTheme.typography.titleMedium)
                            Text(fx.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                1 -> {
                    item {
                        Button(onClick = { lutImportLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth()) {
                            Text("+ Import Custom .cube 3D LUT")
                        }
                    }
                    items(assets.luts) { lut ->
                        StudioCard(Modifier.fillMaxWidth()) {
                            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(lut, style = MaterialTheme.typography.titleMedium)
                                Text("33x33x33 .cube", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                            }
                        }
                    }
                }
                2 -> items(assets.fonts) { font ->
                    StudioCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(font, style = MaterialTheme.typography.titleMedium)
                            Text("SIL OFL / Open", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
                else -> items(assets.sfx) { sfx ->
                    StudioCard(Modifier.fillMaxWidth(), onClick = { vm.auditionSfx(sfx) }) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.MusicNote, null, tint = MaterialTheme.colorScheme.primary)
                                Text(sfx, style = MaterialTheme.typography.titleMedium)
                            }
                            Icon(Icons.Rounded.PlayArrow, "Audition SFX")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiStudioHubScreen(vm: MotionixViewModel, onOpenEditor: () -> Unit) {
    val aiMsg by vm.aiProcessingMessage.collectAsStateWithLifecycle()
    var ttsScript by remember { mutableStateOf("Welcome to MOTIONIX Video Studio!") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("AI Studio — 100% On-Device Offline", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Every AI tool below executes locally on your Android CPU/GPU without uploading your personal footage to any external server.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        aiMsg?.let { msg ->
            StudioCard(Modifier.fillMaxWidth()) {
                Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(msg, modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary)
                    TextButton(onClick = { vm.clearAiMessage() }) { Text("OK") }
                }
            }
        }

        StudioCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Offline Voiceover Synthesis (Android TTS -> Timeline WAV)", style = MaterialTheme.typography.titleMedium)
                OutlinedTextField(
                    value = ttsScript,
                    onValueChange = { ttsScript = it },
                    label = { Text("Narration Script") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(onClick = { vm.synthesizeTtsNarration(ttsScript); onOpenEditor() }) {
                    Icon(Icons.Rounded.RecordVoiceOver, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Generate Narration & Open Timeline")
                }
            }
        }

        val tools = listOf(
            Triple("Silence Detection & Cut Marks", "Scans decoded audio PCM RMS energy offline to mark silence regions.", { vm.runSilenceDetectionOnSelected(); onOpenEditor() }),
            Triple("Scene / Shot Cut Detector", "Analyzes frame luma delta histograms to auto-split multi-shot footage.", { vm.runSceneDetectionOnSelected(); onOpenEditor() }),
            Triple("Smart Auto-Reframe", "Tracks visual edge saliency centroid and builds smooth POS_X keyframes.", { vm.runAutoReframeOnSelected(); onOpenEditor() }),
            Triple("Music Beat Onset Markers", "Detects drum/transient energy peaks and inserts timeline snap markers.", { vm.runBeatDetectionOnSelected(); onOpenEditor() })
        )
        tools.forEach { (title, desc, action) ->
            StudioCard(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.titleMedium)
                        Text(desc, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FilledTonalButton(onClick = action) { Text("Run") }
                }
            }
        }
    }
}

@Composable
private fun NewProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String, AspectRatioPreset, Double) -> Unit
) {
    var title by remember { mutableStateOf("My MOTIONIX Edit") }
    var ratio by remember { mutableStateOf(AspectRatioPreset.PORTRAIT_9_16) }
    var fps by remember { mutableStateOf(30.0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Video Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Project Name") }, singleLine = true)
                Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AspectRatioPreset.entries.filter { it != AspectRatioPreset.CUSTOM }.forEach { preset ->
                        AssistChip(
                            onClick = { ratio = preset },
                            label = { Text(preset.label) },
                            border = if (ratio == preset) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                        )
                    }
                }
                Text("Framerate", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(24.0, 30.0, 60.0).forEach { rate ->
                        AssistChip(
                            onClick = { fps = rate },
                            label = { Text("${rate.toInt()} FPS") },
                            border = if (fps == rate) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onCreate(title, ratio, fps) }) { Text("Create Studio") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
