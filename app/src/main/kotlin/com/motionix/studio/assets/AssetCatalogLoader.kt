package com.motionix.studio.assets

import android.content.Context
import android.media.MediaPlayer
import android.net.Uri
import com.motionix.studio.core.projectmodel.TemplateSchema
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.json.Json
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

data class BundledAssetPack(
    val fonts: List<String>,
    val luts: List<String>,
    val sfx: List<String>,
    val templates: List<TemplateSchema>
)

@Singleton
class AssetCatalogLoader @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private var activePlayer: MediaPlayer? = null

    fun loadAllAssets(): BundledAssetPack {
        val bundledFonts = runCatching { context.assets.list("fonts")?.toList().orEmpty() }.getOrDefault(emptyList())
        val customFonts = File(context.filesDir, "fonts").listFiles()?.map { it.name }.orEmpty()
        val fonts = (bundledFonts + customFonts).distinct().sorted()

        val bundledLuts = runCatching { context.assets.list("luts")?.toList().orEmpty() }.getOrDefault(emptyList())
        val customLuts = File(context.filesDir, "luts").listFiles()?.map { it.name }.orEmpty()
        val luts = (bundledLuts + customLuts).distinct().sorted()

        val sfx = runCatching { context.assets.list("sfx")?.toList().orEmpty() }.getOrDefault(emptyList()).sorted()

        val tplFiles = runCatching { context.assets.list("templates")?.toList().orEmpty() }.getOrDefault(emptyList()).sorted()
        val templates = tplFiles.mapNotNull { fname ->
            runCatching {
                context.assets.open("templates/$fname").bufferedReader().use {
                    json.decodeFromString<TemplateSchema>(it.readText())
                }
            }.getOrNull()
        }

        return BundledAssetPack(fonts = fonts, luts = luts, sfx = sfx, templates = templates)
    }

    fun auditionBundledSfx(sfxAssetName: String) {
        stopSfxAudition()
        runCatching {
            val afd = context.assets.openFd("sfx/$sfxAssetName")
            val mp = MediaPlayer().apply {
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                prepare()
                setOnCompletionListener { it.release() }
                start()
            }
            activePlayer = mp
        }
    }

    fun copySfxAssetToAppFile(sfxAssetName: String): File? {
        return runCatching {
            val outDir = File(context.filesDir, "sfx_cache").apply { mkdirs() }
            val outFile = File(outDir, sfxAssetName)
            if (!outFile.exists()) {
                context.assets.open("sfx/$sfxAssetName").use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
            }
            outFile
        }.getOrNull()
    }

    fun importCustomAssetFile(uri: Uri, targetFolder: String, fileName: String): File? {
        return runCatching {
            val safeName = fileName.replace(Regex("[^A-Za-z0-9._-]"), "_")
            val dir = File(context.filesDir, targetFolder).apply { mkdirs() }
            val dest = File(dir, safeName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
            dest
        }.getOrNull()
    }

    fun stopSfxAudition() {
        runCatching { activePlayer?.stop(); activePlayer?.release() }
        activePlayer = null
    }
}
