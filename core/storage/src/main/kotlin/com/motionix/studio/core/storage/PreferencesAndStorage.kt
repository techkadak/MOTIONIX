package com.motionix.studio.core.storage

import android.content.Context
import android.net.Uri
import android.os.StatFs
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.motionix.studio.core.common.AppError
import com.motionix.studio.core.common.AppResult
import com.motionix.studio.core.common.SecurityValidators
import com.motionix.studio.core.projectmodel.MotionixPackageManifest
import com.motionix.studio.core.projectmodel.PreviewQuality
import com.motionix.studio.core.projectmodel.Project
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.inject.Inject
import javax.inject.Singleton

private val Context.motionixPrefs: DataStore<Preferences> by preferencesDataStore(name = "motionix_user_prefs")

/**
 * 15 Distinct Full-UI Themes changing colors, fonts, card radii, borders, glows & navigation styling.
 */
enum class MotionixThemeId(
    val displayName: String,
    val subtitle: String,
    val isDark: Boolean,
    val fontAsset: String
) {
    STUDIO_NEUTRAL("Studio Neutral", "Color-accurate neutral dark workspace", true, "Inter-Regular.ttf"),
    CYBERPUNK_NEON("Cyberpunk 2099", "Neon cyan/magenta HUD + futuristic tech font", true, "Orbitron-Bold.ttf"),
    AMOLED_PURE("AMOLED Obsidian", "True #000000 OLED battery-saving black", true, "PlusJakartaSans-SemiBold.ttf"),
    STUDIO_LIGHT("Studio Daylight", "High-contrast crisp daylight workspace", false, "PlusJakartaSans-SemiBold.ttf"),
    LIQUID_GLASS("Liquid Glass Pro", "Translucent frosted glass & deep sapphire", true, "SpaceGrotesk-Medium.ttf"),
    HOLOGRAPHIC_3D("Holographic Prism", "Iridescent prismatic gradients & futuristic type", true, "Rajdhani-SemiBold.ttf"),
    SYNTHWAVE_RETRO("Synthwave 84", "Retrowave sunset neon & arcade chrome", true, "Audiowide-Regular.ttf"),
    NEON_ARCADE("Neon Arcade", "Pixel-crisp retro gamer studio", true, "PressStart2P-Regular.ttf"),
    PAPER_INK("Paper & Ink", "Minimal editorial warm paper & serif elegance", false, "PlayfairDisplay-Bold.ttf"),
    CINEMA_GOLD("Cinema Gold", "Luxury theatre dark with warm gold accents", true, "Cinzel-Bold.ttf"),
    EMERALD_PRO("Emerald Grade", "Broadcast forest emerald & mint studio", true, "Outfit-SemiBold.ttf"),
    SUNSET_FILM("Sunset Kodak", "Warm golden-hour amber & burnt film tones", true, "Lora-Variable.ttf"),
    ARCTIC_SLATE("Arctic Frost", "Clean glacier ice light workspace", false, "Montserrat-Bold.ttf"),
    LAVENDER_STUDIO("Lavender Bloom", "Soft pastel violet & dreamy aesthetic", false, "Syne-Bold.ttf"),
    CRIMSON_DIRECTOR("Director Cut", "Bold cinema crimson & carbon slate", true, "JetBrainsMono-Medium.ttf")
}

enum class NavBarStyle(val displayName: String) {
    FLOATING_PILL("Floating Pill"),
    MATERIAL_BAR("Standard Studio Bar"),
    NEON_GLOW("Neon Edge Bar"),
    GLASS_CAPSULE("Glass Capsule"),
    COMPACT_ICON("Minimal Icon Dock")
}

data class UserPreferences(
    val themeId: MotionixThemeId = MotionixThemeId.STUDIO_NEUTRAL,
    val navBarStyle: NavBarStyle = NavBarStyle.FLOATING_PILL,
    val keepPreviewSurroundNeutral: Boolean = true,
    val timelineTrackScale: Float = 1.0f,
    val hapticSnapEnabled: Boolean = true,
    val autoCheckUpdates: Boolean = true,
    val ignoredUpdateVersion: String = "",
    val previewQuality: PreviewQuality = PreviewQuality.AUTO,
    val onboardingCompleted: Boolean = false,
    val languageCode: String = "en",
    val leftHandedMode: Boolean = false,
    val showDiagnosticMeters: Boolean = false
)

data class StorageStats(
    val proxyBytes: Long,
    val thumbnailBytes: Long,
    val autosaveBytes: Long,
    val customAssetsBytes: Long,
    val availableDeviceBytes: Long
) {
    val totalCacheBytes: Long get() = proxyBytes + thumbnailBytes
}

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_ID = stringPreferencesKey("theme_id")
        val NAV_BAR_STYLE = stringPreferencesKey("nav_bar_style")
        val NEUTRAL_PREVIEW = booleanPreferencesKey("keep_preview_neutral")
        val TRACK_SCALE = floatPreferencesKey("timeline_track_scale")
        val HAPTIC_SNAP = booleanPreferencesKey("haptic_snap_enabled")
        val AUTO_UPDATE = booleanPreferencesKey("auto_check_updates")
        val IGNORED_UPDATE = stringPreferencesKey("ignored_update_version")
        val PREVIEW_QUALITY = stringPreferencesKey("preview_quality")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_completed")
        val LANGUAGE = stringPreferencesKey("language_code")
        val LEFT_HANDED = booleanPreferencesKey("left_handed_mode")
        val DIAGNOSTIC_METERS = booleanPreferencesKey("show_diagnostic_meters")
    }

    val preferences: Flow<UserPreferences> = context.motionixPrefs.data.map { p ->
        UserPreferences(
            themeId = runCatching { MotionixThemeId.valueOf(p[Keys.THEME_ID] ?: "") }.getOrDefault(MotionixThemeId.STUDIO_NEUTRAL),
            navBarStyle = runCatching { NavBarStyle.valueOf(p[Keys.NAV_BAR_STYLE] ?: "") }.getOrDefault(NavBarStyle.FLOATING_PILL),
            keepPreviewSurroundNeutral = p[Keys.NEUTRAL_PREVIEW] ?: true,
            timelineTrackScale = p[Keys.TRACK_SCALE] ?: 1.0f,
            hapticSnapEnabled = p[Keys.HAPTIC_SNAP] ?: true,
            autoCheckUpdates = p[Keys.AUTO_UPDATE] ?: true,
            ignoredUpdateVersion = p[Keys.IGNORED_UPDATE] ?: "",
            previewQuality = runCatching { PreviewQuality.valueOf(p[Keys.PREVIEW_QUALITY] ?: "") }.getOrDefault(PreviewQuality.AUTO),
            onboardingCompleted = p[Keys.ONBOARDING_DONE] ?: false,
            languageCode = p[Keys.LANGUAGE] ?: "en",
            leftHandedMode = p[Keys.LEFT_HANDED] ?: false,
            showDiagnosticMeters = p[Keys.DIAGNOSTIC_METERS] ?: false
        )
    }

    suspend fun setTheme(themeId: MotionixThemeId) {
        context.motionixPrefs.edit { it[Keys.THEME_ID] = themeId.name }
    }

    suspend fun setNavBarStyle(style: NavBarStyle) {
        context.motionixPrefs.edit { it[Keys.NAV_BAR_STYLE] = style.name }
    }

    suspend fun setNeutralPreviewSurround(enabled: Boolean) {
        context.motionixPrefs.edit { it[Keys.NEUTRAL_PREVIEW] = enabled }
    }

    suspend fun setTrackScale(scale: Float) {
        context.motionixPrefs.edit { it[Keys.TRACK_SCALE] = scale.coerceIn(0.75f, 1.5f) }
    }

    suspend fun setHapticSnap(enabled: Boolean) {
        context.motionixPrefs.edit { it[Keys.HAPTIC_SNAP] = enabled }
    }

    suspend fun setAutoCheckUpdates(enabled: Boolean) {
        context.motionixPrefs.edit { it[Keys.AUTO_UPDATE] = enabled }
    }

    suspend fun setIgnoredUpdateVersion(version: String) {
        context.motionixPrefs.edit { it[Keys.IGNORED_UPDATE] = version }
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.motionixPrefs.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setPreviewQuality(quality: PreviewQuality) {
        context.motionixPrefs.edit { it[Keys.PREVIEW_QUALITY] = quality.name }
    }

    suspend fun setLanguageCode(code: String) {
        context.motionixPrefs.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setLeftHandedMode(enabled: Boolean) {
        context.motionixPrefs.edit { it[Keys.LEFT_HANDED] = enabled }
    }

    suspend fun setDiagnosticMeters(enabled: Boolean) {
        context.motionixPrefs.edit { it[Keys.DIAGNOSTIC_METERS] = enabled }
    }
}

@Singleton
class SafeStorageManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { encodeDefaults = true; ignoreUnknownKeys = true }

    fun getAvailableBytes(): Long {
        return runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes
        }.getOrDefault(0L)
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        val proxyBytes = folderSize(File(context.cacheDir, "proxies"))
        val thumbBytes = folderSize(File(context.cacheDir, "media_cache")) + folderSize(File(context.cacheDir, "thumbs"))
        val autosaveBytes = folderSize(File(context.filesDir, "autosave"))
        val customBytes = folderSize(File(context.filesDir, "luts")) + folderSize(File(context.filesDir, "fonts"))
        StorageStats(
            proxyBytes = proxyBytes,
            thumbnailBytes = thumbBytes,
            autosaveBytes = autosaveBytes,
            customAssetsBytes = customBytes,
            availableDeviceBytes = getAvailableBytes()
        )
    }

    suspend fun clearGeneratedCaches(): Long = withContext(Dispatchers.IO) {
        val before = folderSize(File(context.cacheDir, "proxies")) +
            folderSize(File(context.cacheDir, "media_cache")) +
            folderSize(File(context.cacheDir, "thumbs"))
        File(context.cacheDir, "proxies").deleteRecursively()
        File(context.cacheDir, "media_cache").deleteRecursively()
        File(context.cacheDir, "thumbs").deleteRecursively()
        File(context.cacheDir, "updates").deleteRecursively()
        before
    }

    suspend fun exportProjectPackage(
        project: Project,
        destUri: Uri,
        includeMedia: Boolean
    ): AppResult<Long> = withContext(Dispatchers.IO) {
        try {
            val out = context.contentResolver.openOutputStream(destUri)
                ?: return@withContext AppResult.Error(AppError.Storage("Cannot open destination output stream"))
            val manifest = MotionixPackageManifest(
                projectId = project.id,
                projectTitle = project.title,
                createdEpochMs = System.currentTimeMillis(),
                includeMedia = includeMedia
            )
            out.use { rawOut ->
                ZipOutputStream(BufferedOutputStream(rawOut)).use { zos ->
                    zos.putNextEntry(ZipEntry("manifest.json"))
                    zos.write(json.encodeToString(manifest).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    zos.putNextEntry(ZipEntry("project.json"))
                    zos.write(json.encodeToString(project).toByteArray(Charsets.UTF_8))
                    zos.closeEntry()

                    if (includeMedia) {
                        project.assets.values.forEach { asset ->
                            runCatching {
                                val uri = Uri.parse(asset.uriString)
                                context.contentResolver.openInputStream(uri)?.use { mediaIn ->
                                    val safeName = asset.displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
                                    zos.putNextEntry(ZipEntry("media/${asset.id}_$safeName"))
                                    mediaIn.copyTo(zos)
                                    zos.closeEntry()
                                }
                            }
                        }
                    }
                }
            }
            AppResult.Success(1L)
        } catch (t: Throwable) {
            AppResult.Error(AppError.Storage("Project export failed: ${t.message}"))
        }
    }

    suspend fun importProjectPackage(sourceUri: Uri): AppResult<Project> = withContext(Dispatchers.IO) {
        val tempDir = File(context.cacheDir, "pkg_import_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val stream = context.contentResolver.openInputStream(sourceUri)
                ?: return@withContext AppResult.Error(AppError.Storage("Cannot read .motionix package"))
            var entries = 0
            var totalUncompressed = 0L

            stream.use { rawIn ->
                ZipInputStream(BufferedInputStream(rawIn)).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        entries++
                        if (entries > SecurityValidators.MAX_ARCHIVE_ENTRIES) {
                            return@withContext AppResult.Error(AppError.Security("Archive entry limit exceeded"))
                        }
                        val safeDest = SecurityValidators.validateZipEntryPath(tempDir, entry.name)
                        if (entry.isDirectory) {
                            safeDest.mkdirs()
                        } else {
                            safeDest.parentFile?.mkdirs()
                            FileOutputStream(safeDest).use { fos ->
                                val buf = ByteArray(8192)
                                while (true) {
                                    val read = zis.read(buf)
                                    if (read <= 0) break
                                    totalUncompressed += read
                                    if (totalUncompressed > SecurityValidators.MAX_ARCHIVE_UNCOMPRESSED_BYTES) {
                                        return@withContext AppResult.Error(AppError.Security("Archive exceeds 2 GiB safety limit"))
                                    }
                                    fos.write(buf, 0, read)
                                }
                            }
                        }
                        zis.closeEntry()
                    }
                }
            }

            val projectFile = File(tempDir, "project.json")
            if (!projectFile.exists()) {
                return@withContext AppResult.Error(AppError.Validation("Invalid .motionix package: missing project.json"))
            }
            val parsed = json.decodeFromString<Project>(projectFile.readText(Charsets.UTF_8))
            AppResult.Success(parsed)
        } catch (sec: SecurityException) {
            AppResult.Error(AppError.Security(sec.message ?: "Unsafe archive entry blocked"))
        } catch (t: Throwable) {
            AppResult.Error(AppError.Validation("Failed to import project package: ${t.message}"))
        } finally {
            tempDir.deleteRecursively()
        }
    }

    private fun folderSize(dir: File): Long {
        if (!dir.exists()) return 0L
        if (dir.isFile) return dir.length()
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
