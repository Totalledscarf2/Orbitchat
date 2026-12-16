package com.example.core.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_ai_models")
data class CachedAiModelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val provider: String,
    val description: String,
    val contextLength: Int,
    val promptPricePerMillion: Double,
    val completionPricePerMillion: Double,
    val supportsVision: Boolean,
    val supportsFiles: Boolean,
    val supportsTools: Boolean,
    val modalityLabel: String,
    val updatedAtMs: Long
)

@Entity(tableName = "cached_spotify_tracks")
data class CachedSpotifyTrackEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val imageUrl: String,
    val uri: String,
    val durationMs: Long,
    val playedAtMs: Long
)

@Dao
interface CachedAiModelDao {
    @Query("SELECT * FROM cached_ai_models ORDER BY provider ASC, name ASC")
    fun observeAll(): Flow<List<CachedAiModelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(models: List<CachedAiModelEntity>)

    @Query("DELETE FROM cached_ai_models WHERE provider = :provider")
    suspend fun clearProvider(provider: String)

    @Transaction
    suspend fun replaceProvider(provider: String, models: List<CachedAiModelEntity>) {
        clearProvider(provider)
        upsertAll(models)
    }
}

@Dao
interface CachedSpotifyTrackDao {
    @Query("SELECT * FROM cached_spotify_tracks ORDER BY playedAtMs DESC LIMIT 30")
    fun observeRecent(): Flow<List<CachedSpotifyTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(tracks: List<CachedSpotifyTrackEntity>)

    @Query("DELETE FROM cached_spotify_tracks")
    suspend fun clearAll()
}

@Database(
    entities = [CachedAiModelEntity::class, CachedSpotifyTrackEntity::class],
    version = 1,
    exportSchema = false
)
abstract class OrbitLocalDatabase : RoomDatabase() {
    abstract fun aiModelDao(): CachedAiModelDao
    abstract fun spotifyTrackDao(): CachedSpotifyTrackDao

    companion object {
        @Volatile
        private var INSTANCE: OrbitLocalDatabase? = null

        fun getInstance(context: Context): OrbitLocalDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OrbitLocalDatabase::class.java,
                    "orbit_local_cache.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
