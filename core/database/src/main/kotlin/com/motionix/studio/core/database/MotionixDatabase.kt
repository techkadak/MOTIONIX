package com.motionix.studio.core.database

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val title: String,
    val mode: String,
    val aspectRatioLabel: String,
    val width: Int,
    val height: Int,
    val fps: Double,
    val durationUs: Long,
    val thumbnailPath: String?,
    val projectJson: String,
    val hasMissingMedia: Boolean,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long
)

@Entity(tableName = "project_snapshots")
data class ProjectSnapshotEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val label: String,
    val projectJson: String,
    val createdAtEpochMs: Long
)

@Entity(tableName = "custom_presets")
data class CustomPresetEntity(
    @PrimaryKey val id: String,
    val category: String, // COLOR, EFFECT_STACK, TEXT_STYLE, TEMPLATE
    val name: String,
    val payloadJson: String,
    val isFavorite: Boolean,
    val createdAtEpochMs: Long
)

@Entity(tableName = "export_history")
data class ExportHistoryEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val projectTitle: String,
    val outputUri: String,
    val width: Int,
    val height: Int,
    val fps: Int,
    val codecMime: String,
    val fileSizeBytes: Long,
    val status: String,
    val createdAtEpochMs: Long
)

@Dao
interface ProjectDao {
    @Query("SELECT * FROM projects ORDER BY updatedAtEpochMs DESC")
    fun observeAllProjects(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE id = :projectId LIMIT 1")
    suspend fun getProjectById(projectId: String): ProjectEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(entity: ProjectEntity)

    @Query("DELETE FROM projects WHERE id = :projectId")
    suspend fun deleteProjectById(projectId: String)

    @Query("SELECT * FROM project_snapshots WHERE projectId = :projectId ORDER BY createdAtEpochMs DESC LIMIT 20")
    fun observeSnapshots(projectId: String): Flow<List<ProjectSnapshotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: ProjectSnapshotEntity)

    @Query("SELECT * FROM custom_presets ORDER BY isFavorite DESC, createdAtEpochMs DESC")
    fun observePresets(): Flow<List<CustomPresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPreset(preset: CustomPresetEntity)

    @Query("DELETE FROM custom_presets WHERE id = :id")
    suspend fun deletePreset(id: String)

    @Query("SELECT * FROM export_history ORDER BY createdAtEpochMs DESC LIMIT 50")
    fun observeExportHistory(): Flow<List<ExportHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExportHistory(item: ExportHistoryEntity)
}

@Database(
    entities = [
        ProjectEntity::class,
        ProjectSnapshotEntity::class,
        CustomPresetEntity::class,
        ExportHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MotionixDatabase : RoomDatabase() {
    abstract fun projectDao(): ProjectDao
}
