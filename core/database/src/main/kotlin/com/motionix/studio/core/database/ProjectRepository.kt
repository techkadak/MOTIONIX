package com.motionix.studio.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.RoomDatabase
import com.motionix.studio.core.projectmodel.Project
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideMotionixDatabase(@ApplicationContext context: Context): MotionixDatabase {
        return Room.databaseBuilder(
            context,
            MotionixDatabase::class.java,
            "motionix_studio.db"
        ).setJournalMode(RoomDatabase.JournalMode.WRITE_AHEAD_LOGGING)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides
    fun provideProjectDao(db: MotionixDatabase): ProjectDao = db.projectDao()
}

@Singleton
class ProjectRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: ProjectDao
) {
    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }

    fun observeProjects(): Flow<List<Project>> = dao.observeAllProjects().map { list ->
        list.mapNotNull { entity ->
            runCatching { json.decodeFromString<Project>(entity.projectJson) }.getOrNull()
        }
    }

    suspend fun getProject(id: String): Project? = withContext(Dispatchers.IO) {
        val autosaveFile = autosaveFileFor(id)
        val dbEntity = dao.getProjectById(id)
        val dbProject = dbEntity?.let { runCatching { json.decodeFromString<Project>(it.projectJson) }.getOrNull() }
        val autosaveProject = if (autosaveFile.exists()) {
            runCatching { json.decodeFromString<Project>(autosaveFile.readText()) }.getOrNull()
        } else null

        when {
            autosaveProject != null && dbProject != null ->
                if (autosaveProject.updatedAtEpochMs >= dbProject.updatedAtEpochMs) autosaveProject else dbProject
            else -> dbProject ?: autosaveProject
        }
    }

    suspend fun saveProject(project: Project) = withContext(Dispatchers.IO) {
        val encoded = json.encodeToString(project)
        val missing = project.assets.values.any { it.isMissing }
        dao.upsertProject(
            ProjectEntity(
                id = project.id,
                title = project.title,
                mode = project.mode.name,
                aspectRatioLabel = project.settings.aspectRatio.label,
                width = project.settings.width,
                height = project.settings.height,
                fps = project.settings.fps,
                durationUs = project.totalDurationUs,
                thumbnailPath = project.thumbnailPath,
                projectJson = encoded,
                hasMissingMedia = missing,
                createdAtEpochMs = project.createdAtEpochMs,
                updatedAtEpochMs = project.updatedAtEpochMs
            )
        )
        writeAtomicAutosave(project.id, encoded)
    }

    suspend fun saveSnapshot(project: Project, label: String) = withContext(Dispatchers.IO) {
        val encoded = json.encodeToString(project)
        dao.insertSnapshot(
            ProjectSnapshotEntity(
                id = "snap_${UUID.randomUUID().toString().take(8)}",
                projectId = project.id,
                label = label,
                projectJson = encoded,
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    fun observeSnapshots(projectId: String): Flow<List<ProjectSnapshotEntity>> = dao.observeSnapshots(projectId)

    suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
        dao.deleteProjectById(projectId)
        autosaveFileFor(projectId).delete()
        File(context.cacheDir, "media_cache/$projectId").deleteRecursively()
    }

    suspend fun duplicateProject(source: Project): Project = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val copy = source.copy(
            id = "proj_${UUID.randomUUID().toString().take(8)}",
            title = "${source.title} (Copy)",
            createdAtEpochMs = now,
            updatedAtEpochMs = now
        )
        saveProject(copy)
        copy
    }

    fun observePresets(): Flow<List<CustomPresetEntity>> = dao.observePresets()

    suspend fun savePreset(category: String, name: String, payloadJson: String) = withContext(Dispatchers.IO) {
        dao.upsertPreset(
            CustomPresetEntity(
                id = "pre_${UUID.randomUUID().toString().take(8)}",
                category = category,
                name = name,
                payloadJson = payloadJson,
                isFavorite = false,
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    fun observeExportHistory(): Flow<List<ExportHistoryEntity>> = dao.observeExportHistory()

    suspend fun recordExport(item: ExportHistoryEntity) = withContext(Dispatchers.IO) {
        dao.insertExportHistory(item)
    }

    private fun autosaveFileFor(projectId: String): File {
        val dir = File(context.filesDir, "autosave")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "$projectId.autosave.json")
    }

    private fun writeAtomicAutosave(projectId: String, encodedJson: String) {
        val target = autosaveFileFor(projectId)
        val tmp = File(target.parentFile, "$projectId.autosave.tmp")
        tmp.writeText(encodedJson)
        if (!tmp.renameTo(target)) {
            target.writeText(encodedJson)
            tmp.delete()
        }
    }
}
