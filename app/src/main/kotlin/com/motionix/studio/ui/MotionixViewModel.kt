package com.motionix.studio.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioTrack
import android.net.Uri
import android.os.Build
import android.view.Surface
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.motionix.studio.BuildConfig
import com.motionix.studio.assets.AssetCatalogLoader
import com.motionix.studio.assets.BundledAssetPack
import com.motionix.studio.core.auth.AuthConfigStatus
import com.motionix.studio.core.auth.AuthRepository
import com.motionix.studio.core.auth.AuthUiState
import com.motionix.studio.core.common.AppResult
import com.motionix.studio.core.common.CubeLutParser
import com.motionix.studio.core.common.ParsedSubtitleCue
import com.motionix.studio.core.common.SubtitleCodec
import com.motionix.studio.core.database.CustomPresetEntity
import com.motionix.studio.core.database.ExportHistoryEntity
import com.motionix.studio.core.database.ProjectRepository
import com.motionix.studio.core.projectmodel.AnimatableProperty
import com.motionix.studio.core.projectmodel.AspectRatioPreset
import com.motionix.studio.core.projectmodel.CaptionCue
import com.motionix.studio.core.projectmodel.Clip
import com.motionix.studio.core.projectmodel.ClipType
import com.motionix.studio.core.projectmodel.ColorGradeSpec
import com.motionix.studio.core.projectmodel.EffectInstance
import com.motionix.studio.core.projectmodel.ExportPreset
import com.motionix.studio.core.projectmodel.FrameInterpolationMode
import com.motionix.studio.core.projectmodel.MaskShape
import com.motionix.studio.core.projectmodel.MaskType
import com.motionix.studio.core.projectmodel.MediaAsset
import com.motionix.studio.core.projectmodel.MediaType
import com.motionix.studio.core.projectmodel.ParticleEffectSpec
import com.motionix.studio.core.projectmodel.ParticleKind
import com.motionix.studio.core.projectmodel.PreviewQuality
import com.motionix.studio.core.projectmodel.Project
import com.motionix.studio.core.projectmodel.ProjectMode
import com.motionix.studio.core.projectmodel.ProjectSettings
import com.motionix.studio.core.projectmodel.SpeedConfig
import com.motionix.studio.core.projectmodel.SpeedPoint
import com.motionix.studio.core.projectmodel.TemplateSchema
import com.motionix.studio.core.projectmodel.TextLayerSpec
import com.motionix.studio.core.projectmodel.Track
import com.motionix.studio.core.projectmodel.TrackType
import com.motionix.studio.core.projectmodel.TransitionInstance
import com.motionix.studio.core.projectmodel.VectorShapeKind
import com.motionix.studio.core.projectmodel.VectorShapeSpec
import com.motionix.studio.core.storage.MotionixThemeId
import com.motionix.studio.core.storage.NavBarStyle
import com.motionix.studio.core.storage.PreferencesRepository
import com.motionix.studio.core.storage.SafeStorageManager
import com.motionix.studio.core.storage.StorageStats
import com.motionix.studio.core.storage.UserPreferences
import com.motionix.studio.core.updater.AppUpdateInfo
import com.motionix.studio.core.updater.InAppUpdateManager
import com.motionix.studio.core.updater.UpdateDownloadProgress
import com.motionix.studio.engine.ai.OnDeviceAiEngine
import com.motionix.studio.engine.audio.AudioDspProcessor
import com.motionix.studio.engine.audio.MultitrackAudioEngine
import com.motionix.studio.engine.media.DeviceCodecProber
import com.motionix.studio.engine.media.HardwareCapabilityReport
import com.motionix.studio.engine.media.MediaProbeRepository
import com.motionix.studio.engine.rendering.ExportProgressState
import com.motionix.studio.engine.rendering.FrameScopeData
import com.motionix.studio.engine.rendering.MotionixEglCompositor
import com.motionix.studio.engine.rendering.OverlayLayerRasterizer
import com.motionix.studio.engine.rendering.VideoExportEngine
import com.motionix.studio.engine.timeline.TimelineCommandProcessor
import com.motionix.studio.engine.timeline.TimelineOperations
import com.motionix.studio.export.MotionixExportService
import dagger.hilt.android.qualifiers.ApplicationContext as AppCtx
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.InputStreamReader
import java.util.UUID
import javax.inject.Inject

enum class EditorToolTab(val label: String) {
    EDIT("Edit"),
    AUDIO("Audio"),
    TEXT("Text"),
    VFX("FX & Trans"),
    COLOR("Color & LUT"),
    MASK("Mask & Key"),
    SPEED("Speed & KF"),
    SHAPES("Graphics"),
    AI("AI Tools")
}

data class PhotoEditorUiState(
    val sourceUri: String? = null,
    val title: String = "Untitled Photo",
    val aspectRatio: AspectRatioPreset = AspectRatioPreset.LANDSCAPE_16_9,
    val colorGrade: ColorGradeSpec = ColorGradeSpec(),
    val textOverlay: TextLayerSpec? = null,
    val activeEffectId: String? = null,
    val useAiCutout: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val exportMessage: String? = null
)

@dagger.hilt.android.lifecycle.HiltViewModel
class MotionixViewModel @Inject constructor(
    @AppCtx private val context: Context,
    private val projectRepository: ProjectRepository,
    private val prefsRepository: PreferencesRepository,
    private val storageManager: SafeStorageManager,
    private val authRepository: AuthRepository,
    private val updateManager: InAppUpdateManager,
    private val mediaProbe: MediaProbeRepository,
    private val audioEngine: MultitrackAudioEngine,
    private val exportEngine: VideoExportEngine,
    private val aiEngine: OnDeviceAiEngine,
    private val assetLoader: AssetCatalogLoader
) : ViewModel() {

    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    val preferences: StateFlow<UserPreferences> = prefsRepository.preferences
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    val projects: StateFlow<List<Project>> = projectRepository.observeProjects()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val presets: StateFlow<List<CustomPresetEntity>> = projectRepository.observePresets()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val exportHistory: StateFlow<List<ExportHistoryEntity>> = projectRepository.observeExportHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val authState: StateFlow<AuthUiState> = authRepository.authState
    val voiceoverInputLevel: StateFlow<Float> = audioEngine.voiceoverInputLevel

    private val _assets = MutableStateFlow(assetLoader.loadAllAssets())
    val assets: StateFlow<BundledAssetPack> = _assets.asStateFlow()

    private val _hardwareReport = MutableStateFlow(DeviceCodecProber.probe())
    val hardwareReport: StateFlow<HardwareCapabilityReport> = _hardwareReport.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0, 0, 0, 0, 0))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    // In-App Self-Updater State
    private val _availableUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val availableUpdate: StateFlow<AppUpdateInfo?> = _availableUpdate.asStateFlow()

    private val _updateDownloadProgress = MutableStateFlow<UpdateDownloadProgress?>(null)
    val updateDownloadProgress: StateFlow<UpdateDownloadProgress?> = _updateDownloadProgress.asStateFlow()

    private val _updateStatusMessage = MutableStateFlow<String?>(null)
    val updateStatusMessage: StateFlow<String?> = _updateStatusMessage.asStateFlow()

    private val _needsInstallPermission = MutableStateFlow(false)
    val needsInstallPermission: StateFlow<Boolean> = _needsInstallPermission.asStateFlow()

    // Studio Timeline Session
    private val commandProcessor = TimelineCommandProcessor(createEmptyProject("Untitled Studio", AspectRatioPreset.PORTRAIT_9_16))
    val activeProject: StateFlow<Project> = commandProcessor.project

    private val _playheadUs = MutableStateFlow(0L)
    val playheadUs: StateFlow<Long> = _playheadUs.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _previewSpeed = MutableStateFlow(1.0f)
    val previewSpeed: StateFlow<Float> = _previewSpeed.asStateFlow()

    private val _selectedClipId = MutableStateFlow<String?>(null)
    val selectedClipId: StateFlow<String?> = _selectedClipId.asStateFlow()

    private val _activeToolTab = MutableStateFlow(EditorToolTab.EDIT)
    val activeToolTab: StateFlow<EditorToolTab> = _activeToolTab.asStateFlow()

    private val _showSafeGuides = MutableStateFlow(false)
    val showSafeGuides: StateFlow<Boolean> = _showSafeGuides.asStateFlow()

    private val _showScopesOverlay = MutableStateFlow(false)
    val showScopesOverlay: StateFlow<Boolean> = _showScopesOverlay.asStateFlow()

    private val _beforeAfterBypass = MutableStateFlow(false)
    val beforeAfterBypass: StateFlow<Boolean> = _beforeAfterBypass.asStateFlow()

    private val _scopeData = MutableStateFlow<FrameScopeData?>(null)
    val scopeData: StateFlow<FrameScopeData?> = _scopeData.asStateFlow()

    private val _thumbnailStrips = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val thumbnailStrips: StateFlow<Map<String, List<String>>> = _thumbnailStrips.asStateFlow()

    private val _waveformPeaks = MutableStateFlow<Map<String, FloatArray>>(emptyMap())
    val waveformPeaks: StateFlow<Map<String, FloatArray>> = _waveformPeaks.asStateFlow()

    private val _isRecordingVoiceover = MutableStateFlow(false)
    val isRecordingVoiceover: StateFlow<Boolean> = _isRecordingVoiceover.asStateFlow()

    private val _aiProcessingMessage = MutableStateFlow<String?>(null)
    val aiProcessingMessage: StateFlow<String?> = _aiProcessingMessage.asStateFlow()

    private val _studioToast = MutableStateFlow<String?>(null)
    val studioToast: StateFlow<String?> = _studioToast.asStateFlow()

    private val _exportProgress = MutableStateFlow<ExportProgressState?>(null)
    val exportProgress: StateFlow<ExportProgressState?> = _exportProgress.asStateFlow()

    private val _photoState = MutableStateFlow(PhotoEditorUiState())
    val photoState: StateFlow<PhotoEditorUiState> = _photoState.asStateFlow()

    private var playbackJob: Job? = null
    private var exportJob: Job? = null
    private var activeAudioTrack: AudioTrack? = null
    private var previewCompositor: MotionixEglCompositor? = null
    private var renderJob: Job? = null

    init {
        refreshStorageStats()
        viewModelScope.launch {
            val prefs = prefsRepository.preferences.first()
            if (prefs.autoCheckUpdates) {
                checkForUpdates(manual = false)
            }
        }
    }

    fun clearStudioToast() { _studioToast.value = null }
    fun clearAiMessage() { _aiProcessingMessage.value = null }
    fun clearUpdateStatusMessage() { _updateStatusMessage.value = null }

    // -------------------------------------------------------------------------
    // Themes, Workspace Customization & Settings
    // -------------------------------------------------------------------------
    fun selectTheme(themeId: MotionixThemeId) = viewModelScope.launch { prefsRepository.setTheme(themeId) }
    fun selectNavBarStyle(style: NavBarStyle) = viewModelScope.launch { prefsRepository.setNavBarStyle(style) }
    fun setNeutralPreview(enabled: Boolean) = viewModelScope.launch { prefsRepository.setNeutralPreviewSurround(enabled) }
    fun setTrackScale(scale: Float) = viewModelScope.launch { prefsRepository.setTrackScale(scale) }
    fun setHapticSnap(enabled: Boolean) = viewModelScope.launch { prefsRepository.setHapticSnap(enabled) }
    fun setAutoUpdate(enabled: Boolean) = viewModelScope.launch { prefsRepository.setAutoCheckUpdates(enabled) }
    fun setPreviewQuality(q: PreviewQuality) = viewModelScope.launch { prefsRepository.setPreviewQuality(q) }
    fun setOnboardingCompleted() = viewModelScope.launch { prefsRepository.setOnboardingCompleted(true) }
    fun setLanguage(code: String) = viewModelScope.launch { prefsRepository.setLanguageCode(code) }
    fun setLeftHanded(enabled: Boolean) = viewModelScope.launch { prefsRepository.setLeftHandedMode(enabled) }
    fun setDiagnosticMeters(enabled: Boolean) = viewModelScope.launch { prefsRepository.setDiagnosticMeters(enabled) }

    fun refreshStorageStats() {
        viewModelScope.launch { _storageStats.value = storageManager.computeStorageStats() }
    }

    fun clearCaches() {
        viewModelScope.launch {
            val freed = storageManager.clearGeneratedCaches()
            refreshStorageStats()
            _studioToast.value = "Cleared ${"%.1f".format(freed / (1024.0 * 1024.0))} MB cache safely"
        }
    }

    // -------------------------------------------------------------------------
    // In-App Self-Updater (Dual-Channel GitHub Releases + Direct APK Install)
    // -------------------------------------------------------------------------
    fun checkForUpdates(manual: Boolean) {
        viewModelScope.launch {
            if (manual) _updateStatusMessage.value = "Checking for latest release..."
            when (
                val res = updateManager.checkForUpdate(
                    BuildConfig.GITHUB_OWNER,
                    BuildConfig.GITHUB_REPO,
                    BuildConfig.VERSION_NAME.substringBefore('-'),
                    BuildConfig.VERSION_CODE
                )
            ) {
                is AppResult.Success -> {
                    val info = res.data
                    val ignored = prefsRepository.preferences.first().ignoredUpdateVersion
                    if (info != null && (manual || info.versionName != ignored)) {
                        _availableUpdate.value = info
                        _updateDownloadProgress.value = null
                        _needsInstallPermission.value = false
                        if (manual) _updateStatusMessage.value = "Update v${info.versionName} available!"
                    } else if (manual) {
                        _updateStatusMessage.value = "You are on the latest version (v${BuildConfig.VERSION_NAME})."
                    }
                }
                is AppResult.Error -> {
                    if (manual) _updateStatusMessage.value = res.error.message
                }
            }
        }
    }

    fun startUpdateDownloadAndInstall() {
        val info = _availableUpdate.value ?: return
        if (!updateManager.canInstallPackages()) {
            _needsInstallPermission.value = true
            return
        }
        _needsInstallPermission.value = false
        val ready = _updateDownloadProgress.value
        if (ready is UpdateDownloadProgress.ReadyToInstall && ready.apkFile.exists()) {
            updateManager.launchInAppApkInstaller(ready.apkFile)
            return
        }
        viewModelScope.launch {
            updateManager.downloadUpdateApk(info).collect { state ->
                _updateDownloadProgress.value = state
                if (state is UpdateDownloadProgress.ReadyToInstall) {
                    updateManager.launchInAppApkInstaller(state.apkFile)
                }
            }
        }
    }

    fun openInstallUnknownSourcesSettings() {
        runCatching {
            context.startActivity(updateManager.createManageUnknownSourcesIntent())
        }
        _needsInstallPermission.value = false
    }

    fun dismissUpdateDialog() {
        _availableUpdate.value = null
        _updateDownloadProgress.value = null
    }

    fun skipUpdateVersion() {
        val ver = _availableUpdate.value?.versionName ?: return
        viewModelScope.launch { prefsRepository.setIgnoredUpdateVersion(ver) }
        dismissUpdateDialog()
    }

    // -------------------------------------------------------------------------
    // Project Creation, Loading, Templates & .motionix Packages
    // -------------------------------------------------------------------------
    fun createNewVideoProject(title: String, ratio: AspectRatioPreset, fps: Double = 30.0): Project {
        val proj = createEmptyProject(title.ifBlank { "Studio Project" }, ratio, fps)
        loadProjectIntoEditor(proj)
        viewModelScope.launch { projectRepository.saveProject(proj) }
        return proj
    }

    fun createSampleShowcaseProject(): Project {
        val now = System.currentTimeMillis()
        val id = "proj_${UUID.randomUUID().toString().take(8)}"
        val vTrack = Track(
            id = "track_v1",
            name = "Main Video",
            type = TrackType.MAIN_VIDEO,
            zIndex = 0,
            clips = listOf(
                Clip(
                    id = "sample_bg",
                    clipType = ClipType.SHAPE,
                    name = "Backdrop Canvas",
                    timelineStartUs = 0L,
                    timelineDurationUs = 4_000_000L,
                    assetDurationUs = 4_000_000L,
                    shapeSpec = VectorShapeSpec(
                        kind = VectorShapeKind.ROUNDED_RECT,
                        fillColorArgb = 0xFF1A2540L,
                        gradientEndColorArgb = 0xFF0A0F1DL,
                        widthNorm = 0.94f,
                        heightNorm = 0.94f
                    )
                )
            )
        )
        val pTrack = Track(
            id = "track_fx",
            name = "Particles",
            type = TrackType.SHAPE_STICKER,
            zIndex = 1,
            clips = listOf(
                Clip(
                    id = "sample_part",
                    clipType = ClipType.PARTICLE,
                    name = "Neon Embers",
                    timelineStartUs = 0L,
                    timelineDurationUs = 4_000_000L,
                    particleSpec = ParticleEffectSpec(ParticleKind.EMBERS, density = 0.6f, speed = 1.1f)
                )
            )
        )
        val tTrack = Track(
            id = "track_txt",
            name = "Title Overlay",
            type = TrackType.TEXT,
            zIndex = 2,
            clips = listOf(
                Clip(
                    id = "sample_txt",
                    clipType = ClipType.TEXT,
                    name = "MOTIONIX Title",
                    timelineStartUs = 200_000L,
                    timelineDurationUs = 3_600_000L,
                    textSpec = TextLayerSpec(
                        text = "MOTIONIX\nSTUDIO",
                        fontAssetName = "Orbitron-Bold.ttf",
                        fontSizeSp = 48f,
                        colorArgb = 0xFF00F0FFL,
                        gradientEndColorArgb = 0xFFFFFFFFL,
                        inAnimation = com.motionix.studio.core.projectmodel.TextAnimationKind.SCALE_POP
                    )
                )
            )
        )
        val proj = Project(
            id = id,
            title = "Sample Motion Showcase",
            mode = ProjectMode.VIDEO,
            settings = ProjectSettings(aspectRatio = AspectRatioPreset.PORTRAIT_9_16, width = 1080, height = 1920, fps = 30.0),
            tracks = listOf(vTrack, pTrack, tTrack),
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        loadProjectIntoEditor(proj)
        viewModelScope.launch { projectRepository.saveProject(proj) }
        return proj
    }

    fun applyTemplate(template: TemplateSchema) {
        val now = System.currentTimeMillis()
        val cloned = template.project.copy(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = template.title,
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        loadProjectIntoEditor(cloned)
        viewModelScope.launch { projectRepository.saveProject(cloned) }
    }

    fun openExistingProject(projectId: String) {
        viewModelScope.launch {
            val loaded = projectRepository.getProject(projectId) ?: return@launch
            // Check URI readability on open
            val updatedAssets = loaded.assets.mapValues { (_, asset) ->
                asset.copy(isMissing = !mediaProbe.isUriAccessible(asset.uriString))
            }
            val verified = loaded.copy(assets = updatedAssets)
            loadProjectIntoEditor(verified)
            verified.assets.values.forEach { extractAssetPreviews(it) }
        }
    }

    fun loadProjectIntoEditor(project: Project) {
        pausePlayback()
        commandProcessor.loadProject(project)
        _playheadUs.value = 0L
        _selectedClipId.value = project.tracks.firstOrNull()?.clips?.firstOrNull()?.id
        requestPreviewRender()
    }

    fun deleteProject(projectId: String) = viewModelScope.launch { projectRepository.deleteProject(projectId) }
    fun duplicateProject(project: Project) = viewModelScope.launch { projectRepository.duplicateProject(project) }
    fun renameProject(project: Project, newTitle: String) = viewModelScope.launch {
        if (newTitle.isNotBlank()) projectRepository.saveProject(project.copy(title = newTitle.trim(), updatedAtEpochMs = System.currentTimeMillis()))
    }

    fun saveCheckpointSnapshot(label: String = "Manual Snapshot") {
        viewModelScope.launch {
            projectRepository.saveSnapshot(activeProject.value, label)
            _studioToast.value = "Checkpoint saved"
        }
    }

    fun exportProjectPackage(project: Project, destUri: Uri, includeMedia: Boolean) {
        viewModelScope.launch {
            when (val res = storageManager.exportProjectPackage(project, destUri, includeMedia)) {
                is AppResult.Success -> _studioToast.value = "Exported .motionix project package"
                is AppResult.Error -> _studioToast.value = res.error.message
            }
        }
    }

    fun importProjectPackage(sourceUri: Uri) {
        viewModelScope.launch {
            when (val res = storageManager.importProjectPackage(sourceUri)) {
                is AppResult.Success -> {
                    val imported = res.data.copy(
                        id = "proj_${UUID.randomUUID().toString().take(8)}",
                        updatedAtEpochMs = System.currentTimeMillis()
                    )
                    projectRepository.saveProject(imported)
                    _studioToast.value = "Imported ${imported.title}"
                }
                is AppResult.Error -> _studioToast.value = res.error.message
            }
        }
    }

    // -------------------------------------------------------------------------
    // Media Import & Missing Media Relinking
    // -------------------------------------------------------------------------
    fun importMediaUris(uris: List<Uri>, forcedType: MediaType? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            for (uri in uris) {
                runCatching {
                    context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                when (val probed = mediaProbe.probeMedia(uri, forcedType)) {
                    is AppResult.Success -> {
                        val asset = probed.data
                        addAssetAndClipToTimeline(asset)
                        extractAssetPreviews(asset)
                    }
                    is AppResult.Error -> _studioToast.value = probed.error.message
                }
            }
        }
    }

    fun relinkMissingAsset(assetId: String, newUri: Uri) {
        viewModelScope.launch {
            runCatching { context.contentResolver.takePersistableUriPermission(newUri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            when (val res = mediaProbe.probeMedia(newUri)) {
                is AppResult.Success -> {
                    val probed = res.data.copy(id = assetId, isMissing = false)
                    commitTimelineEdit("Relink Media") { proj ->
                        val newAssets = proj.assets.toMutableMap().apply { put(assetId, probed) }
                        val newTracks = proj.tracks.map { t ->
                            t.copy(clips = t.clips.map { c -> if (c.assetId == assetId) c.copy(sourceUriSnapshot = newUri.toString()) else c })
                        }
                        proj.copy(assets = newAssets, tracks = newTracks)
                    }
                    extractAssetPreviews(probed)
                    _studioToast.value = "Media relinked cleanly"
                }
                is AppResult.Error -> _studioToast.value = res.error.message
            }
        }
    }

    private fun addAssetAndClipToTimeline(asset: MediaAsset) {
        val clipType = when (asset.mediaType) {
            MediaType.VIDEO -> ClipType.VIDEO
            MediaType.IMAGE -> ClipType.IMAGE
            MediaType.AUDIO -> ClipType.AUDIO
            else -> return
        }
        val targetTrackType = when (clipType) {
            ClipType.VIDEO -> TrackType.MAIN_VIDEO
            ClipType.IMAGE -> {
                val mainEmpty = activeProject.value.tracks.firstOrNull { it.type == TrackType.MAIN_VIDEO }?.clips.isNullOrEmpty()
                if (mainEmpty) TrackType.MAIN_VIDEO else TrackType.OVERLAY_VIDEO
            }
            ClipType.AUDIO -> TrackType.AUDIO_MUSIC
            else -> TrackType.MAIN_VIDEO
        }
        commitTimelineEdit("Import ${asset.displayName}") { proj ->
            var p = proj.copy(assets = proj.assets + (asset.id to asset))
            var track = p.tracks.firstOrNull { it.type == targetTrackType }
            if (track == null) {
                p = TimelineOperations.addTrack(p, targetTrackType, targetTrackType.name.replace('_', ' '))
                track = p.tracks.last()
            }
            val clip = Clip(
                id = "clip_${UUID.randomUUID().toString().take(8)}",
                assetId = asset.id,
                sourceUriSnapshot = asset.uriString,
                clipType = clipType,
                name = asset.displayName,
                sourceInUs = 0L,
                sourceOutUs = asset.durationUs,
                timelineStartUs = if (targetTrackType == TrackType.MAIN_VIDEO) 0L else _playheadUs.value,
                timelineDurationUs = asset.durationUs,
                assetDurationUs = asset.durationUs
            )
            _selectedClipId.value = clip.id
            TimelineOperations.appendClip(p, track.id, clip)
        }
    }

    private fun extractAssetPreviews(asset: MediaAsset) {
        viewModelScope.launch {
            if (asset.mediaType == MediaType.VIDEO || asset.mediaType == MediaType.IMAGE) {
                val thumbs = mediaProbe.extractThumbnailStrip(asset, 8)
                if (thumbs.isNotEmpty()) {
                    _thumbnailStrips.value = _thumbnailStrips.value + (asset.id to thumbs)
                }
            }
            if (asset.audioChannels > 0 || asset.mediaType == MediaType.AUDIO) {
                val peaks = mediaProbe.extractAudioWaveformPeaks(asset, 140)
                _waveformPeaks.value = _waveformPeaks.value + (asset.id to peaks)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Real-Time Preview Surface & Transport Controls
    // -------------------------------------------------------------------------
    fun attachPreviewSurface(surface: Surface?, width: Int, height: Int) {
        renderJob?.cancel()
        if (surface == null) {
            viewModelScope.launch(Dispatchers.Default) {
                previewCompositor?.release()
                previewCompositor = null
            }
            return
        }
        viewModelScope.launch(Dispatchers.Default) {
            previewCompositor?.release()
            previewCompositor = MotionixEglCompositor(context).apply {
                initializeEgl(surface, width.coerceAtLeast(320), height.coerceAtLeast(320), recordable = false)
            }
            renderCurrentFrameInternal()
        }
    }

    fun requestPreviewRender() {
        renderJob?.cancel()
        renderJob = viewModelScope.launch(Dispatchers.Default) {
            renderCurrentFrameInternal()
        }
    }

    private fun renderCurrentFrameInternal() {
        val comp = previewCompositor ?: return
        val proj = activeProject.value
        val plan = TimelineOperations.evaluateRenderFramePlan(proj, _playheadUs.value)
        val filteredPlan = if (_beforeAfterBypass.value) {
            plan.copy(
                activeLayers = plan.activeLayers.map {
                    it.copy(clip = it.clip.copy(effects = emptyList(), colorGrade = ColorGradeSpec()))
                }
            )
        } else plan

        comp.renderFrame(proj, filteredPlan)
        if (_showScopesOverlay.value) {
            val bmp = comp.readCurrentFrameBitmap()
            _scopeData.value = MotionixEglCompositor.analyzeBitmapScopes(bmp)
            bmp.recycle()
        }
    }

    fun togglePlayPause() {
        if (_isPlaying.value) pausePlayback() else startPlayback()
    }

    private fun startPlayback() {
        val total = activeProject.value.totalDurationUs
        if (total <= 0L) return
        if (_playheadUs.value >= total) _playheadUs.value = 0L
        _isPlaying.value = true

        viewModelScope.launch {
            val mix = audioEngine.renderProjectAudioMix(activeProject.value, _playheadUs.value, total)
            if (mix.left.isNotEmpty() && _isPlaying.value) {
                activeAudioTrack = audioEngine.playPcmBufferPreview(mix)
            }
        }

        playbackJob = viewModelScope.launch(Dispatchers.Default) {
            var lastTick = System.nanoTime()
            while (isActive && _isPlaying.value) {
                val now = System.nanoTime()
                val dtUs = ((now - lastTick) / 1_000L * _previewSpeed.value).toLong().coerceAtLeast(0L)
                lastTick = now
                val next = _playheadUs.value + dtUs
                if (next >= activeProject.value.totalDurationUs) {
                    _playheadUs.value = 0L
                    pausePlayback()
                    break
                } else {
                    _playheadUs.value = next
                    renderCurrentFrameInternal()
                }
                delay(33L)
            }
        }
    }

    fun pausePlayback() {
        _isPlaying.value = false
        playbackJob?.cancel()
        playbackJob = null
        runCatching { activeAudioTrack?.stop(); activeAudioTrack?.release() }
        activeAudioTrack = null
    }

    fun seekToUs(us: Long) {
        val maxUs = activeProject.value.totalDurationUs.coerceAtLeast(0L)
        _playheadUs.value = us.coerceIn(0L, maxUs)
        requestPreviewRender()
    }

    fun stepFrame(deltaFrames: Int) {
        pausePlayback()
        val fps = activeProject.value.settings.fps.coerceAtLeast(1.0)
        val stepUs = (1_000_000.0 / fps).toLong() * deltaFrames
        seekToUs(_playheadUs.value + stepUs)
    }

    fun setPreviewSpeed(speed: Float) { _previewSpeed.value = speed.coerceIn(0.25f, 4f) }
    fun selectClip(clipId: String?) { _selectedClipId.value = clipId }
    fun selectToolTab(tab: EditorToolTab) { _activeToolTab.value = tab }
    fun toggleSafeGuides() { _showSafeGuides.value = !_showSafeGuides.value }
    fun toggleScopes() {
        _showScopesOverlay.value = !_showScopesOverlay.value
        requestPreviewRender()
    }
    fun setBeforeAfterBypass(bypass: Boolean) {
        _beforeAfterBypass.value = bypass
        requestPreviewRender()
    }

    // -------------------------------------------------------------------------
    // Timeline Mutations, Undo/Redo & Autosave
    // -------------------------------------------------------------------------
    val canUndo: Boolean get() = commandProcessor.canUndo
    val canRedo: Boolean get() = commandProcessor.canRedo

    fun undo() {
        if (commandProcessor.undo()) {
            persistActiveProjectAsync()
            requestPreviewRender()
        }
    }

    fun redo() {
        if (commandProcessor.redo()) {
            persistActiveProjectAsync()
            requestPreviewRender()
        }
    }

    fun commitTimelineEdit(label: String, transactionId: String? = null, transform: (Project) -> Project) {
        commandProcessor.applyEdit(label, transactionId) { p -> transform(p) }
        persistActiveProjectAsync()
        requestPreviewRender()
    }

    private fun persistActiveProjectAsync() {
        val snapshot = activeProject.value
        viewModelScope.launch { projectRepository.saveProject(snapshot) }
    }

    fun getSelectedClip(): Clip? {
        val id = _selectedClipId.value ?: return null
        return activeProject.value.tracks.flatMap { it.clips }.firstOrNull { it.id == id }
    }

    fun splitSelectedAtPlayhead() {
        val id = _selectedClipId.value ?: return
        commitTimelineEdit("Split Clip") { TimelineOperations.splitClipAtPlayhead(it, id, _playheadUs.value) }
    }

    fun deleteSelected(ripple: Boolean) {
        val id = _selectedClipId.value ?: return
        commitTimelineEdit("Delete Clip") { TimelineOperations.deleteClip(it, id, ripple) }
        _selectedClipId.value = null
    }

    fun duplicateSelected() {
        val id = _selectedClipId.value ?: return
        commitTimelineEdit("Duplicate Clip") { TimelineOperations.duplicateClip(it, id) }
    }

    fun freezeFrameSelected() {
        val id = _selectedClipId.value ?: return
        commitTimelineEdit("Freeze Frame") { TimelineOperations.freezeFrameAtPlayhead(it, id, _playheadUs.value) }
    }

    fun toggleReverseSelected() {
        val id = _selectedClipId.value ?: return
        commitTimelineEdit("Reverse Clip") { p -> TimelineOperations.updateClip(p, id) { it.copy(isReversed = !it.isReversed) } }
    }

    fun detachAudioSelected() {
        val id = _selectedClipId.value ?: return
        commitTimelineEdit("Detach Audio") { TimelineOperations.detachAudio(it, id) }
    }

    fun slipSelected(deltaUs: Long) {
        val id = _selectedClipId.value ?: return
        commitTimelineEdit("Slip Clip") { TimelineOperations.slipClip(it, id, deltaUs) }
    }

    fun addMarkerAtPlayhead(label: String = "Marker") {
        commitTimelineEdit("Add Marker") { TimelineOperations.addMarker(it, _playheadUs.value, label) }
    }

    fun updateAspectRatio(preset: AspectRatioPreset) {
        commitTimelineEdit("Aspect ${preset.label}") { p ->
            p.copy(settings = p.settings.copy(aspectRatio = preset, width = preset.width, height = preset.height))
        }
    }

    fun toggleTrackMute(trackId: String) = commitTimelineEdit("Mute Track") { p ->
        TimelineOperations.updateTrack(p, trackId) { it.copy(isMuted = !it.isMuted) }
    }

    fun toggleTrackSolo(trackId: String) = commitTimelineEdit("Solo Track") { p ->
        TimelineOperations.updateTrack(p, trackId) { it.copy(isSolo = !it.isSolo) }
    }

    fun toggleTrackLock(trackId: String) = commitTimelineEdit("Lock Track") { p ->
        TimelineOperations.updateTrack(p, trackId) { it.copy(isLocked = !it.isLocked) }
    }

    fun toggleTrackVisible(trackId: String) = commitTimelineEdit("Hide/Show Track") { p ->
        TimelineOperations.updateTrack(p, trackId) { it.copy(isVisible = !it.isVisible) }
    }

    fun addAdjustmentLayer() {
        commitTimelineEdit("Add Adjustment Layer") { proj ->
            var p = proj
            var track = p.tracks.firstOrNull { it.type == TrackType.ADJUSTMENT }
            if (track == null) {
                p = TimelineOperations.addTrack(p, TrackType.ADJUSTMENT, "Adjustment")
                track = p.tracks.last()
            }
            val adj = Clip(
                id = "adj_${UUID.randomUUID().toString().take(8)}",
                clipType = ClipType.ADJUSTMENT,
                name = "Adjustment Layer",
                timelineStartUs = _playheadUs.value,
                timelineDurationUs = 4_000_000L
            )
            _selectedClipId.value = adj.id
            TimelineOperations.appendClip(p, track.id, adj)
        }
    }

    fun addTextLayer(spec: TextLayerSpec = TextLayerSpec()) {
        commitTimelineEdit("Add Text") { proj ->
            var p = proj
            var track = p.tracks.firstOrNull { it.type == TrackType.TEXT }
            if (track == null) {
                p = TimelineOperations.addTrack(p, TrackType.TEXT, "Text & Titles")
                track = p.tracks.last()
            }
            val txtClip = Clip(
                id = "txt_${UUID.randomUUID().toString().take(8)}",
                clipType = ClipType.TEXT,
                name = spec.text.lines().firstOrNull()?.take(18) ?: "Title",
                timelineStartUs = _playheadUs.value,
                timelineDurationUs = 3_500_000L,
                textSpec = spec
            )
            _selectedClipId.value = txtClip.id
            TimelineOperations.appendClip(p, track.id, txtClip)
        }
    }

    fun addVectorShape(kind: VectorShapeKind) {
        commitTimelineEdit("Add Shape ${kind.name}") { proj ->
            var p = proj
            var track = p.tracks.firstOrNull { it.type == TrackType.SHAPE_STICKER }
            if (track == null) {
                p = TimelineOperations.addTrack(p, TrackType.SHAPE_STICKER, "Graphics")
                track = p.tracks.last()
            }
            val shapeClip = Clip(
                id = "shp_${UUID.randomUUID().toString().take(8)}",
                clipType = ClipType.SHAPE,
                name = kind.name.lowercase().replaceFirstChar { it.uppercase() },
                timelineStartUs = _playheadUs.value,
                timelineDurationUs = 3_000_000L,
                shapeSpec = VectorShapeSpec(kind = kind)
            )
            _selectedClipId.value = shapeClip.id
            TimelineOperations.appendClip(p, track.id, shapeClip)
        }
    }

    fun addParticleOverlay(kind: ParticleKind) {
        commitTimelineEdit("Add Particles ${kind.name}") { proj ->
            var p = proj
            var track = p.tracks.firstOrNull { it.type == TrackType.SHAPE_STICKER }
            if (track == null) {
                p = TimelineOperations.addTrack(p, TrackType.SHAPE_STICKER, "Graphics")
                track = p.tracks.last()
            }
            val pClip = Clip(
                id = "prt_${UUID.randomUUID().toString().take(8)}",
                clipType = ClipType.PARTICLE,
                name = "${kind.name.lowercase().replaceFirstChar { it.uppercase() }} FX",
                timelineStartUs = _playheadUs.value,
                timelineDurationUs = 4_000_000L,
                particleSpec = ParticleEffectSpec(kind = kind)
            )
            _selectedClipId.value = pClip.id
            TimelineOperations.appendClip(p, track.id, pClip)
        }
    }

    fun addBundledSfxToTimeline(sfxFileName: String) {
        viewModelScope.launch {
            val file = assetLoader.copySfxAssetToAppFile(sfxFileName) ?: return@launch
            when (val probed = mediaProbe.probeMedia(Uri.fromFile(file), MediaType.AUDIO)) {
                is AppResult.Success -> {
                    val asset = probed.data.copy(displayName = sfxFileName)
                    commitTimelineEdit("Add SFX $sfxFileName") { proj ->
                        var p = proj.copy(assets = proj.assets + (asset.id to asset))
                        var track = p.tracks.firstOrNull { it.type == TrackType.AUDIO_SFX }
                        if (track == null) {
                            p = TimelineOperations.addTrack(p, TrackType.AUDIO_SFX, "Sound FX")
                            track = p.tracks.last()
                        }
                        val clip = Clip(
                            id = "sfx_${UUID.randomUUID().toString().take(8)}",
                            assetId = asset.id,
                            sourceUriSnapshot = asset.uriString,
                            clipType = ClipType.AUDIO,
                            name = sfxFileName.substringBeforeLast('.'),
                            sourceInUs = 0L,
                            sourceOutUs = asset.durationUs,
                            timelineStartUs = _playheadUs.value,
                            timelineDurationUs = asset.durationUs,
                            assetDurationUs = asset.durationUs
                        )
                        TimelineOperations.appendClip(p, track.id, clip)
                    }
                    extractAssetPreviews(asset)
                    _studioToast.value = "Added SFX to timeline"
                }
                is AppResult.Error -> _studioToast.value = probed.error.message
            }
        }
    }

    fun auditionSfx(sfxFileName: String) = assetLoader.auditionBundledSfx(sfxFileName)

    fun importCustomLut(uri: Uri) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { CubeLutParser.parse(InputStreamReader(it)) }
            }
            when (parsed) {
                is AppResult.Success -> {
                    val fileName = "${parsed.data.title.replace(Regex("[^A-Za-z0-9_-]"), "_")}.cube"
                    assetLoader.importCustomAssetFile(uri, "luts", fileName)
                    _assets.value = assetLoader.loadAllAssets()
                    _studioToast.value = "Imported LUT: ${parsed.data.title}"
                }
                is AppResult.Error -> _studioToast.value = parsed.error.message
                null -> _studioToast.value = "Could not open .cube file"
            }
        }
    }

    fun importCustomFont(uri: Uri, name: String) {
        viewModelScope.launch {
            val saved = assetLoader.importCustomAssetFile(uri, "fonts", name)
            if (saved != null) {
                _assets.value = assetLoader.loadAllAssets()
                _studioToast.value = "Imported font: ${saved.name}"
            }
        }
    }

    fun saveColorGradeAsPreset(name: String, grade: ColorGradeSpec) {
        viewModelScope.launch {
            projectRepository.savePreset("COLOR", name, json.encodeToString(grade))
            _studioToast.value = "Saved color preset: $name"
        }
    }

    fun applySubtitlesFromText(rawContent: String, isVtt: Boolean) {
        val parsed = if (isVtt) SubtitleCodec.parseVtt(rawContent) else SubtitleCodec.parseSrt(rawContent)
        if (parsed.isEmpty()) {
            _studioToast.value = "No valid subtitle cues found"
            return
        }
        commitTimelineEdit("Import Subtitles") { proj ->
            var p = proj
            var track = p.tracks.firstOrNull { it.type == TrackType.CAPTIONS }
            if (track == null) {
                p = TimelineOperations.addTrack(p, TrackType.CAPTIONS, "Captions")
                track = p.tracks.last()
            }
            val captionClips = parsed.map { cue ->
                Clip(
                    id = "cap_${UUID.randomUUID().toString().take(6)}",
                    clipType = ClipType.CAPTION,
                    name = cue.text.take(24),
                    timelineStartUs = cue.startMs * 1000L,
                    timelineDurationUs = (cue.endMs - cue.startMs).coerceAtLeast(300L) * 1000L,
                    textSpec = TextLayerSpec(
                        text = cue.text,
                        fontAssetName = "Montserrat-Bold.ttf",
                        fontSizeSp = 28f,
                        backgroundColorArgb = 0xAA000000L
                    )
                )
            }
            val captionCues = parsed.map {
                CaptionCue("cue_${it.index}", it.startMs * 1000L, it.endMs * 1000L, it.text)
            }
            p = TimelineOperations.updateTrack(p, track.id) { t -> t.copy(clips = (t.clips + captionClips).sortedBy { it.timelineStartUs }) }
            p.copy(captions = p.captions + captionCues)
        }
        _studioToast.value = "Imported ${parsed.size} subtitle cues"
    }

    fun exportSubtitlesToUri(destUri: Uri, asVtt: Boolean) {
        viewModelScope.launch(Dispatchers.IO) {
            val clips = activeProject.value.tracks
                .filter { it.type == TrackType.CAPTIONS || it.type == TrackType.TEXT }
                .flatMap { it.clips }
                .sortedBy { it.timelineStartUs }
            val cues = clips.mapIndexed { idx, c ->
                ParsedSubtitleCue(
                    index = idx + 1,
                    startMs = c.timelineStartUs / 1000L,
                    endMs = (c.timelineStartUs + c.timelineDurationUs) / 1000L,
                    text = c.textSpec?.text ?: c.name
                )
            }
            val text = if (asVtt) SubtitleCodec.exportVtt(cues) else SubtitleCodec.exportSrt(cues)
            runCatching {
                context.contentResolver.openOutputStream(destUri)?.use { it.write(text.toByteArray(Charsets.UTF_8)) }
            }
            _studioToast.value = "Exported ${cues.size} captions"
        }
    }

    // -------------------------------------------------------------------------
    // Voiceover Recording
    // -------------------------------------------------------------------------
    fun toggleVoiceoverRecording() {
        if (_isRecordingVoiceover.value) {
            _isRecordingVoiceover.value = false
            return
        }
        _isRecordingVoiceover.value = true
        val startAtUs = _playheadUs.value
        val projId = activeProject.value.id
        viewModelScope.launch {
            val wav = audioEngine.recordVoiceoverWav(projId) { _isRecordingVoiceover.value }
            _isRecordingVoiceover.value = false
            if (wav != null) {
                when (val probed = mediaProbe.probeMedia(Uri.fromFile(wav), MediaType.AUDIO)) {
                    is AppResult.Success -> {
                        val asset = probed.data.copy(displayName = wav.name)
                        commitTimelineEdit("Record Voiceover") { proj ->
                            var p = proj.copy(assets = proj.assets + (asset.id to asset))
                            var track = p.tracks.firstOrNull { it.type == TrackType.AUDIO_VOICEOVER }
                            if (track == null) {
                                p = TimelineOperations.addTrack(p, TrackType.AUDIO_VOICEOVER, "Voiceover")
                                track = p.tracks.last()
                            }
                            val clip = Clip(
                                id = "vo_${UUID.randomUUID().toString().take(8)}",
                                assetId = asset.id,
                                sourceUriSnapshot = asset.uriString,
                                clipType = ClipType.AUDIO,
                                name = "Voiceover",
                                sourceInUs = 0L,
                                sourceOutUs = asset.durationUs,
                                timelineStartUs = startAtUs,
                                timelineDurationUs = asset.durationUs,
                                assetDurationUs = asset.durationUs,
                                audioSpec = com.motionix.studio.core.projectmodel.ClipAudioSpec(
                                    automation = com.motionix.studio.core.projectmodel.AudioAutomation(duckingTrigger = true)
                                )
                            )
                            TimelineOperations.appendClip(p, track.id, clip)
                        }
                        extractAssetPreviews(asset)
                        _studioToast.value = "Voiceover added to timeline"
                    }
                    is AppResult.Error -> _studioToast.value = probed.error.message
                }
            }
        }
    }

    // -------------------------------------------------------------------------
    // Real On-Device AI Studio Tools
    // -------------------------------------------------------------------------
    fun runBeatDetectionOnSelected() {
        val clip = getSelectedClip() ?: return
        val uri = clip.sourceUriSnapshot ?: return
        viewModelScope.launch {
            _aiProcessingMessage.value = "Analyzing audio transients for beats..."
            val pcm = withContext(Dispatchers.IO) { audioEngine.decodeClipPcmStereo(uri) }
            if (pcm == null) {
                _aiProcessingMessage.value = "No decodable audio stream found."
                return@launch
            }
            val beats = withContext(Dispatchers.Default) { AudioDspProcessor.detectBeatOnsetsUs(pcm.first) }
            commitTimelineEdit("Add Beat Markers") { proj ->
                var p = proj
                beats.forEachIndexed { idx, beatUs ->
                    val timelineUs = clip.timelineStartUs + (beatUs - clip.sourceInUs)
                    if (timelineUs in clip.timelineStartUs..(clip.timelineStartUs + clip.timelineDurationUs)) {
                        p = TimelineOperations.addMarker(p, timelineUs, "Beat ${idx + 1}", isBeat = true)
                    }
                }
                p
            }
            _aiProcessingMessage.value = "Added ${beats.size} beat snap markers on timeline."
        }
    }

    fun runSilenceDetectionOnSelected() {
        val clip = getSelectedClip() ?: return
        val uri = clip.sourceUriSnapshot ?: return
        viewModelScope.launch {
            _aiProcessingMessage.value = "Scanning audio PCM for silence gaps..."
            when (val res = aiEngine.detectSilenceRegions(uri)) {
                is AppResult.Success -> {
                    val regions = res.data
                    if (regions.isEmpty()) {
                        _aiProcessingMessage.value = "No silence intervals >= 0.6s detected."
                    } else {
                        commitTimelineEdit("Silence Cut Markers") { proj ->
                            var p = proj
                            regions.forEachIndexed { idx, r ->
                                p = TimelineOperations.addMarker(p, clip.timelineStartUs + r.startUs, "Silence ${idx + 1}")
                            }
                            p
                        }
                        _aiProcessingMessage.value = "Detected ${regions.size} silence regions and marked split points."
                    }
                }
                is AppResult.Error -> _aiProcessingMessage.value = res.error.message
            }
        }
    }

    fun runSceneDetectionOnSelected() {
        val clip = getSelectedClip() ?: return
        val uri = clip.sourceUriSnapshot ?: return
        viewModelScope.launch {
            _aiProcessingMessage.value = "Scanning video frames for scene cuts..."
            when (val res = aiEngine.detectSceneCuts(uri, clip.assetDurationUs)) {
                is AppResult.Success -> {
                    val cuts = res.data
                    commitTimelineEdit("Split at Scene Cuts") { proj ->
                        var p = proj
                        var targetId = clip.id
                        cuts.forEach { cut ->
                            val tUs = clip.timelineStartUs + (cut.timeUs - clip.sourceInUs)
                            p = TimelineOperations.splitClipAtPlayhead(p, targetId, tUs)
                        }
                        p
                    }
                    _aiProcessingMessage.value = "Found ${cuts.size} scene transitions."
                }
                is AppResult.Error -> _aiProcessingMessage.value = res.error.message
            }
        }
    }

    fun runAutoReframeOnSelected() {
        val clip = getSelectedClip() ?: return
        val uri = clip.sourceUriSnapshot ?: return
        viewModelScope.launch {
            _aiProcessingMessage.value = "Tracking visual saliency for Auto-Reframe..."
            when (val res = aiEngine.generateAutoReframeKeyframes(clip, uri)) {
                is AppResult.Success -> {
                    commitTimelineEdit("Smart Auto-Reframe") { proj ->
                        TimelineOperations.updateClip(proj, clip.id) { c ->
                            c.copy(
                                keyframeTracks = c.keyframeTracks.filterNot { it.property == AnimatableProperty.POS_X } + res.data
                            )
                        }
                    }
                    _aiProcessingMessage.value = "Generated smooth Auto-Reframe POS_X keyframes."
                }
                is AppResult.Error -> _aiProcessingMessage.value = res.error.message
            }
        }
    }

    fun synthesizeTtsNarration(script: String) {
        viewModelScope.launch {
            _aiProcessingMessage.value = "Synthesizing offline voice narration..."
            when (val res = aiEngine.synthesizeSpeechToWav(script, activeProject.value.id)) {
                is AppResult.Success -> {
                    val wav = res.data
                    when (val probed = mediaProbe.probeMedia(Uri.fromFile(wav), MediaType.AUDIO)) {
                        is AppResult.Success -> {
                            val asset = probed.data.copy(displayName = "AI Narration")
                            commitTimelineEdit("AI Voiceover") { proj ->
                                var p = proj.copy(assets = proj.assets + (asset.id to asset))
                                var track = p.tracks.firstOrNull { it.type == TrackType.AUDIO_VOICEOVER }
                                if (track == null) {
                                    p = TimelineOperations.addTrack(p, TrackType.AUDIO_VOICEOVER, "Voiceover")
                                    track = p.tracks.last()
                                }
                                val clip = Clip(
                                    id = "tts_${UUID.randomUUID().toString().take(8)}",
                                    assetId = asset.id,
                                    sourceUriSnapshot = asset.uriString,
                                    clipType = ClipType.AUDIO,
                                    name = script.take(18),
                                    sourceInUs = 0L,
                                    sourceOutUs = asset.durationUs,
                                    timelineStartUs = _playheadUs.value,
                                    timelineDurationUs = asset.durationUs,
                                    assetDurationUs = asset.durationUs
                                )
                                TimelineOperations.appendClip(p, track.id, clip)
                            }
                            extractAssetPreviews(asset)
                            _aiProcessingMessage.value = "Offline narration added to Voiceover track."
                        }
                        is AppResult.Error -> _aiProcessingMessage.value = probed.error.message
                    }
                }
                is AppResult.Error -> _aiProcessingMessage.value = res.error.message
            }
        }
    }

    // -------------------------------------------------------------------------
    // Companion Photo & Thumbnail Editor
    // -------------------------------------------------------------------------
    fun loadPhotoUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            val bmp = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (bmp != null) {
                _photoState.value = _photoState.value.copy(sourceUri = uri.toString(), previewBitmap = bmp, exportMessage = null)
            }
        }
    }

    fun updatePhotoState(transform: (PhotoEditorUiState) -> PhotoEditorUiState) {
        _photoState.value = transform(_photoState.value)
    }

    fun applyPhotoCutoutMatte() {
        val cur = _photoState.value.previewBitmap ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val matted = aiEngine.generateOnDeviceSubjectMatte(cur)
            _photoState.value = _photoState.value.copy(useAiCutout = true, previewBitmap = matted)
        }
    }

    fun exportEditedPhoto(asPng: Boolean) {
        val state = _photoState.value
        val src = state.previewBitmap ?: return
        viewModelScope.launch(Dispatchers.Default) {
            val fname = "MOTIONIX_Photo_${System.currentTimeMillis()}.${if (asPng) "png" else "jpg"}"
            val outBmp = if (state.textOverlay != null) {
                val canvasBmp = src.copy(Bitmap.Config.ARGB_8888, true)
                val canvas = android.graphics.Canvas(canvasBmp)
                val txtClip = Clip("p_txt", clipType = ClipType.TEXT, name = "Photo Text", textSpec = state.textOverlay)
                OverlayLayerRasterizer.renderTextLayerBitmap(context, txtClip, 500_000L, canvasBmp.width, canvasBmp.height)?.let { ov ->
                    canvas.drawBitmap(ov, 0f, 0f, null)
                    ov.recycle()
                }
                canvasBmp
            } else src

            when (val res = exportEngine.exportPhotoStill(outBmp, fname, asPng)) {
                is AppResult.Success -> _photoState.value = _photoState.value.copy(exportMessage = "Saved to Pictures/MOTIONIX/$fname")
                is AppResult.Error -> _photoState.value = _photoState.value.copy(exportMessage = res.error.message)
            }
        }
    }

    // -------------------------------------------------------------------------
    // Hardware-Accelerated Video Export (Foreground Service)
    // -------------------------------------------------------------------------
    fun estimateExportSizeBytes(preset: ExportPreset): Long {
        val dur = (preset.rangeEndUs ?: activeProject.value.totalDurationUs) - (preset.rangeStartUs ?: 0L)
        return exportEngine.estimateOutputBytes(dur.coerceAtLeast(1_000_000L), preset)
    }

    fun startExport(preset: ExportPreset) {
        pausePlayback()
        MotionixExportService.resetCancelFlag()
        val startIntent = Intent(context, MotionixExportService::class.java).apply {
            action = MotionixExportService.ACTION_START
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(startIntent)
        else context.startService(startIntent)

        val proj = activeProject.value
        val outName = "${proj.title.replace(Regex("[^A-Za-z0-9_-]"), "_")}_${preset.height}p.mp4"
        exportJob = viewModelScope.launch {
            exportEngine.exportProjectMp4(proj, preset, outName).collect { state ->
                _exportProgress.value = state
                when (state) {
                    is ExportProgressState.Rendering -> {
                        val upd = Intent(context, MotionixExportService::class.java).apply {
                            action = MotionixExportService.ACTION_UPDATE_PROGRESS
                            putExtra(MotionixExportService.EXTRA_PERCENT, state.percent)
                            putExtra(MotionixExportService.EXTRA_STAGE, "Rendering frame ${state.currentFrame}/${state.totalFrames}")
                        }
                        context.startService(upd)
                        if (MotionixExportService.cancelRequested.value) {
                            cancelExport()
                        }
                    }
                    is ExportProgressState.Completed -> {
                        context.startService(Intent(context, MotionixExportService::class.java).apply { action = MotionixExportService.ACTION_STOP })
                        projectRepository.recordExport(
                            ExportHistoryEntity(
                                id = "exp_${UUID.randomUUID().toString().take(8)}",
                                projectId = proj.id,
                                projectTitle = proj.title,
                                outputUri = state.outputUri.toString(),
                                width = preset.width,
                                height = preset.height,
                                fps = preset.fps,
                                codecMime = preset.codecMime,
                                fileSizeBytes = state.fileSizeBytes,
                                status = "COMPLETED",
                                createdAtEpochMs = System.currentTimeMillis()
                            )
                        )
                    }
                    is ExportProgressState.Failed -> {
                        context.startService(Intent(context, MotionixExportService::class.java).apply { action = MotionixExportService.ACTION_STOP })
                    }
                    else -> Unit
                }
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _exportProgress.value = null
        context.startService(Intent(context, MotionixExportService::class.java).apply { action = MotionixExportService.ACTION_STOP })
    }

    fun clearExportResult() { _exportProgress.value = null }

    // Auth helpers
    fun getAuthConfigStatus(): AuthConfigStatus = authRepository.getConfigStatus()
    fun signInEmail(email: String, pass: String) {
        viewModelScope.launch {
            when (val r = authRepository.signInWithEmail(email, pass)) {
                is AppResult.Error -> _studioToast.value = r.error.message
                is AppResult.Success -> _studioToast.value = "Signed in as ${r.data.displayName}"
            }
        }
    }

    fun signOut() { viewModelScope.launch { authRepository.signOut() } }

    private fun createEmptyProject(title: String, ratio: AspectRatioPreset, fps: Double = 30.0): Project {
        val now = System.currentTimeMillis()
        return Project(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = title,
            mode = ProjectMode.VIDEO,
            settings = ProjectSettings(aspectRatio = ratio, width = ratio.width, height = ratio.height, fps = fps),
            tracks = listOf(
                Track("track_v1", "Main Video", TrackType.MAIN_VIDEO, zIndex = 0),
                Track("track_a1", "Audio", TrackType.AUDIO_MUSIC, zIndex = 1, colorLabelArgb = 0xFF1E6B52L)
            ),
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
    }

    override fun onCleared() {
        super.onCleared()
        pausePlayback()
        assetLoader.stopSfxAudition()
        previewCompositor?.release()
    }
}
