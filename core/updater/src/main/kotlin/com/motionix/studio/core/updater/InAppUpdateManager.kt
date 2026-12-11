package com.motionix.studio.core.updater

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.motionix.studio.core.common.AppError
import com.motionix.studio.core.common.AppResult
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class CurrentReleaseManifest(
    val version: String,
    val versionCode: Int = 0,
    val apkUrl: String,
    val size: Long = 0L,
    val notes: String = "",
    val whatsNew: List<String> = emptyList()
)

@Serializable
private data class GitHubReleaseAsset(
    val name: String = "",
    val size: Long = 0L,
    @SerialName("browser_download_url") val browserDownloadUrl: String = ""
)

@Serializable
private data class GitHubLatestReleaseResponse(
    @SerialName("tag_name") val tagName: String = "",
    val name: String = "",
    val body: String = "",
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    val assets: List<GitHubReleaseAsset> = emptyList()
)

data class AppUpdateInfo(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val sizeBytes: Long,
    val summaryText: String,
    val whatsNewItems: List<String>,
    val sourceChannel: String
)

sealed interface UpdateDownloadProgress {
    data object Starting : UpdateDownloadProgress
    data class Downloading(val bytesRead: Long, val totalBytes: Long, val percent: Int) : UpdateDownloadProgress
    data class ReadyToInstall(val apkFile: File) : UpdateDownloadProgress
    data class Failed(val message: String) : UpdateDownloadProgress
}

object UpdateVersionComparator {
    fun normalize(version: String): String = version.trim().removePrefix("v").removePrefix("V")

    fun parseSemVerParts(version: String): List<Int> {
        val core = normalize(version).substringBefore('-').substringBefore('+')
        return core.split('.').mapNotNull { it.trim().toIntOrNull() }
    }

    fun isRemoteNewer(
        currentVersionName: String,
        currentVersionCode: Int,
        remoteVersionName: String,
        remoteVersionCode: Int
    ): Boolean {
        if (remoteVersionCode > 0 && currentVersionCode > 0 && remoteVersionCode != currentVersionCode) {
            return remoteVersionCode > currentVersionCode
        }
        val curParts = parseSemVerParts(currentVersionName)
        val remParts = parseSemVerParts(remoteVersionName)
        val maxLen = maxOf(curParts.size, remParts.size)
        for (i in 0 until maxLen) {
            val c = curParts.getOrElse(i) { 0 }
            val r = remParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    fun extractWhatsNewBullets(rawBody: String, explicitList: List<String>): List<String> {
        if (explicitList.isNotEmpty()) return explicitList
        val parsed = rawBody.lines()
            .map { it.trim() }
            .filter { it.startsWith("-") || it.startsWith("*") || it.startsWith("•") }
            .map { it.removePrefix("-").removePrefix("*").removePrefix("•").trim() }
            .filter { it.isNotBlank() }
        if (parsed.isNotEmpty()) return parsed.take(10)
        return rawBody.lines().map { it.trim() }.filter { it.isNotBlank() }.take(5)
    }

    fun computeVersionCodeFromTag(version: String): Int {
        val parts = parseSemVerParts(version)
        val major = parts.getOrElse(0) { 0 }
        val minor = parts.getOrElse(1) { 0 }
        val patch = parts.getOrElse(2) { 0 }
        return major * 10000 + minor * 100 + patch
    }
}

@Singleton
class InAppUpdateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    /**
     * Checks dual channels:
     * 1) Raw releases/current.json (no API rate limit)
     * 2) GitHub Releases API latest endpoint (enriches full changelog & exact APK size)
     */
    suspend fun checkForUpdate(
        githubOwner: String,
        githubRepo: String,
        currentVersionName: String,
        currentVersionCode: Int
    ): AppResult<AppUpdateInfo?> = withContext(Dispatchers.IO) {
        val manifestResult = fetchCurrentJsonManifest(githubOwner, githubRepo)
        val releaseResult = fetchGitHubLatestRelease(githubOwner, githubRepo)

        val candidate: AppUpdateInfo? = when {
            releaseResult != null && manifestResult != null -> {
                val ghCode = UpdateVersionComparator.computeVersionCodeFromTag(releaseResult.versionName)
                val mfCode = manifestResult.versionCode
                if (ghCode >= mfCode) releaseResult else manifestResult
            }
            releaseResult != null -> releaseResult
            manifestResult != null -> manifestResult
            else -> return@withContext AppResult.Error(AppError.Network("Unable to reach update channel. Check internet connectivity."))
        }

        if (candidate != null && UpdateVersionComparator.isRemoteNewer(
                currentVersionName,
                currentVersionCode,
                candidate.versionName,
                candidate.versionCode
            )
        ) {
            AppResult.Success(candidate)
        } else {
            AppResult.Success(null)
        }
    }

    private fun fetchCurrentJsonManifest(owner: String, repo: String): AppUpdateInfo? {
        return runCatching {
            val url = "https://raw.githubusercontent.com/$owner/$repo/main/releases/current.json?ts=${System.currentTimeMillis() / 60000}"
            val req = Request.Builder().url(url).header("User-Agent", "MOTIONIX-Updater").build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val parsed = json.decodeFromString<CurrentReleaseManifest>(body)
                if (parsed.apkUrl.isBlank()) return null
                AppUpdateInfo(
                    versionName = UpdateVersionComparator.normalize(parsed.version),
                    versionCode = parsed.versionCode,
                    apkUrl = parsed.apkUrl,
                    sizeBytes = parsed.size,
                    summaryText = parsed.notes,
                    whatsNewItems = UpdateVersionComparator.extractWhatsNewBullets(parsed.notes, parsed.whatsNew),
                    sourceChannel = "current.json"
                )
            }
        }.getOrNull()
    }

    private fun fetchGitHubLatestRelease(owner: String, repo: String): AppUpdateInfo? {
        return runCatching {
            val url = "https://api.github.com/repos/$owner/$repo/releases/latest"
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MOTIONIX-Updater")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val body = resp.body?.string() ?: return null
                val parsed = json.decodeFromString<GitHubLatestReleaseResponse>(body)
                if (parsed.draft || parsed.prerelease) return null
                val apkAsset = parsed.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) } ?: return null
                val normVer = UpdateVersionComparator.normalize(parsed.tagName)
                AppUpdateInfo(
                    versionName = normVer,
                    versionCode = UpdateVersionComparator.computeVersionCodeFromTag(normVer),
                    apkUrl = apkAsset.browserDownloadUrl,
                    sizeBytes = apkAsset.size,
                    summaryText = parsed.name.ifBlank { "MOTIONIX v$normVer" },
                    whatsNewItems = UpdateVersionComparator.extractWhatsNewBullets(parsed.body, emptyList()),
                    sourceChannel = "GitHub Releases"
                )
            }
        }.getOrNull()
    }

    fun downloadUpdateApk(info: AppUpdateInfo): Flow<UpdateDownloadProgress> = flow {
        emit(UpdateDownloadProgress.Starting)
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Clean previous APKs
        updatesDir.listFiles()?.forEach { it.delete() }

        val partFile = File(updatesDir, "MOTIONIX-v${info.versionName}.apk.part")
        val finalFile = File(updatesDir, "MOTIONIX-v${info.versionName}.apk")

        val req = Request.Builder().url(info.apkUrl).header("User-Agent", "MOTIONIX-Updater").build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) {
                emit(UpdateDownloadProgress.Failed("Download failed (HTTP ${resp.code})"))
                return@flow
            }
            val body = resp.body ?: run {
                emit(UpdateDownloadProgress.Failed("Empty APK response"))
                return@flow
            }
            val total = body.contentLength().takeIf { it > 0L } ?: info.sizeBytes
            var downloaded = 0L
            var lastPercent = -1

            body.byteStream().use { input ->
                FileOutputStream(partFile).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val pct = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                        if (pct != lastPercent) {
                            lastPercent = pct
                            emit(UpdateDownloadProgress.Downloading(downloaded, total, pct))
                        }
                    }
                    output.flush()
                }
            }
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
            if (finalFile.length() < 100_000L) {
                emit(UpdateDownloadProgress.Failed("Downloaded APK appears incomplete"))
                return@flow
            }
            emit(UpdateDownloadProgress.ReadyToInstall(finalFile))
        }
    }.flowOn(Dispatchers.IO)

    fun canInstallPackages(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else true
    }

    fun createManageUnknownSourcesIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchInAppApkInstaller(apkFile: File): AppResult<Unit> {
        return try {
            val contentUri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            @Suppress("DEPRECATION")
            val installIntent = Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_RETURN_RESULT, false)
            }
            context.startActivity(installIntent)
            AppResult.Success(Unit)
        } catch (t: Throwable) {
            AppResult.Error(AppError.Unknown("Could not launch installer: ${t.message}", t))
        }
    }
}
