package com.motionix.studio

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.motionix.studio.core.designsystem.MotionixInAppUpdateDialog
import com.motionix.studio.core.designsystem.MotionixTheme
import com.motionix.studio.core.projectmodel.AspectRatioPreset
import com.motionix.studio.ui.MotionixViewModel
import com.motionix.studio.ui.screens.ExportScreen
import com.motionix.studio.ui.screens.MainHubScaffold
import com.motionix.studio.ui.screens.MainNavTab
import com.motionix.studio.ui.screens.OnboardingScreen
import com.motionix.studio.ui.screens.PhotoEditorScreen
import com.motionix.studio.ui.screens.StudioEditorScreen
import dagger.hilt.android.AndroidEntryPoint

private enum class AppRoute { HUB, EDITOR, PHOTO_EDITOR, EXPORT }

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MotionixViewModel by viewModels()
    private val pendingOpenEditor = mutableStateOf(false)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingShareIntent(intent)

        setContent {
            val prefs by viewModel.preferences.collectAsStateWithLifecycle()
            val updateInfo by viewModel.availableUpdate.collectAsStateWithLifecycle()
            val downloadProgress by viewModel.updateDownloadProgress.collectAsStateWithLifecycle()
            val needsInstallPerm by viewModel.needsInstallPermission.collectAsStateWithLifecycle()

            val windowSize = calculateWindowSizeClass(this)
            val isExpandedWidth = windowSize.widthSizeClass >= WindowWidthSizeClass.Medium

            var currentRoute by rememberSaveable { mutableStateOf(AppRoute.HUB) }
            var selectedTab by rememberSaveable { mutableStateOf(MainNavTab.HOME) }
            if (pendingOpenEditor.value) {
                currentRoute = AppRoute.EDITOR
                pendingOpenEditor.value = false
            }

            MotionixTheme(
                themeId = prefs.themeId,
                keepPreviewNeutral = prefs.keepPreviewSurroundNeutral
            ) {
                updateInfo?.let { info ->
                    MotionixInAppUpdateDialog(
                        updateInfo = info,
                        downloadProgress = downloadProgress,
                        needsInstallPermission = needsInstallPerm,
                        onDownloadAndInstall = { viewModel.startUpdateDownloadAndInstall() },
                        onGrantInstallPermission = { viewModel.openInstallUnknownSourcesSettings() },
                        onDismissLater = { viewModel.dismissUpdateDialog() },
                        onSkipVersion = { viewModel.skipUpdateVersion() }
                    )
                }

                if (!prefs.onboardingCompleted) {
                    OnboardingScreen(
                        onStartSample = {
                            viewModel.setOnboardingCompleted()
                            viewModel.createSampleShowcaseProject()
                            currentRoute = AppRoute.EDITOR
                        },
                        onContinueToApp = {
                            viewModel.setOnboardingCompleted()
                        }
                    )
                } else {
                    when (currentRoute) {
                        AppRoute.HUB -> MainHubScaffold(
                            vm = viewModel,
                            isExpandedWidth = isExpandedWidth,
                            selectedTab = selectedTab,
                            onSelectTab = { selectedTab = it },
                            onOpenEditor = { currentRoute = AppRoute.EDITOR },
                            onOpenPhotoEditor = { currentRoute = AppRoute.PHOTO_EDITOR }
                        )
                        AppRoute.EDITOR -> StudioEditorScreen(
                            vm = viewModel,
                            isExpandedWidth = isExpandedWidth,
                            onBack = { currentRoute = AppRoute.HUB },
                            onOpenExport = { currentRoute = AppRoute.EXPORT }
                        )
                        AppRoute.PHOTO_EDITOR -> PhotoEditorScreen(
                            vm = viewModel,
                            onBack = { currentRoute = AppRoute.HUB }
                        )
                        AppRoute.EXPORT -> ExportScreen(
                            vm = viewModel,
                            onBack = { currentRoute = AppRoute.EDITOR }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingShareIntent(intent)
    }

    private fun handleIncomingShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND) {
            val sharedUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            if (sharedUri != null) {
                viewModel.setOnboardingCompleted()
                viewModel.createNewVideoProject("Shared Import", AspectRatioPreset.PORTRAIT_9_16)
                viewModel.importMediaUris(listOf(sharedUri))
                pendingOpenEditor.value = true
            }
        }
    }
}
