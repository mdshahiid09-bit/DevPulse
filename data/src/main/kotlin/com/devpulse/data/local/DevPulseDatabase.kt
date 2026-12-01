package com.devpulse.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_repos")
data class CachedRepoEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val fullName: String,
    val ownerLogin: String,
    val ownerAvatarUrl: String?,
    val description: String?,
    val isPrivate: Boolean,
    val isFork: Boolean,
    val isArchived: Boolean,
    val defaultBranch: String,
    val language: String?,
    val starsCount: Int,
    val forksCount: Int,
    val openIssuesCount: Int,
    val watchersCount: Int,
    val htmlUrl: String,
    val cloneUrl: String,
    val topicsCsv: String,
    val updatedAt: String
)

@Entity(tableName = "pinned_repos")
data class PinnedRepoEntity(
    @PrimaryKey val fullName: String
)

@Entity(tableName = "cached_runs")
data class CachedWorkflowRunEntity(
    @PrimaryKey val id: Long,
    val workflowId: Long,
    val name: String,
    val displayTitle: String,
    val status: String,
    val conclusion: String?,
    val branch: String?,
    val commitSha: String,
    val actorLogin: String?,
    val actorAvatarUrl: String?,
    val event: String,
    val runNumber: Int,
    val createdAt: String,
    val updatedAt: String,
    val htmlUrl: String,
    val repoFullName: String
)

@Dao
interface RepoDao {
    @Query("SELECT * FROM cached_repos ORDER BY updatedAt DESC")
    fun observeRepos(): Flow<List<CachedRepoEntity>>

    @Query("SELECT fullName FROM pinned_repos")
    fun observePinned(): Flow<List<String>>

    @Query("SELECT EXISTS(SELECT 1 FROM pinned_repos WHERE fullName = :fullName)")
    suspend fun isPinned(fullName: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRepos(repos: List<CachedRepoEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun pinRepo(entity: PinnedRepoEntity)

    @Query("DELETE FROM pinned_repos WHERE fullName = :fullName")
    suspend fun unpinRepo(fullName: String)

    @Query("DELETE FROM cached_repos WHERE fullName = :fullName")
    suspend fun deleteRepo(fullName: String)

    @Query("DELETE FROM cached_repos")
    suspend fun clearRepos()
}

@Dao
interface WorkflowRunDao {
    @Query("SELECT * FROM cached_runs ORDER BY createdAt DESC LIMIT 100")
    fun observeRuns(): Flow<List<CachedWorkflowRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRuns(runs: List<CachedWorkflowRunEntity>)

    @Query("DELETE FROM cached_runs")
    suspend fun clearRuns()
}

@Database(
    entities = [CachedRepoEntity::class, PinnedRepoEntity::class, CachedWorkflowRunEntity::class],
    version = 1,
    exportSchema = false
)
abstract class DevPulseDatabase : RoomDatabase() {
    abstract fun repoDao(): RepoDao
    abstract fun workflowRunDao(): WorkflowRunDao
}
