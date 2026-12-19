package com.example.core.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

// Separate from the disposable model/Spotify cache: never use destructive migrations.
@Entity(tableName = "projects", primaryKeys = ["owner", "id"])
internal data class CodeProjectRow(
    val owner: String,
    val id: String,
    val metadataJson: String,
    val htmlHash: String,
    val updatedAt: Long,
    val baseToken: String?,
    val pending: Boolean,
    val deleted: Boolean
)

@Entity(
    tableName = "revisions",
    primaryKeys = ["owner", "projectId", "position"],
    foreignKeys = [ForeignKey(
        entity = CodeProjectRow::class,
        parentColumns = ["owner", "id"],
        childColumns = ["owner", "projectId"],
        onDelete = ForeignKey.CASCADE
    )],
    indices = [Index(value = ["owner", "projectId"])]
)
internal data class CodeRevisionRow(
    val owner: String,
    val projectId: String,
    val position: Int,
    val metadataJson: String,
    val htmlHash: String
)

@Entity(tableName = "migrations")
internal data class CodeMigrationRow(@androidx.room.PrimaryKey val name: String, val sourceHash: String)

@Dao
internal interface CodeStudioDao {
    @Query("SELECT * FROM projects WHERE owner = :owner ORDER BY updatedAt DESC")
    fun observeProjects(owner: String): Flow<List<CodeProjectRow>>

    @Query("SELECT * FROM projects WHERE owner = :owner ORDER BY updatedAt DESC")
    suspend fun projects(owner: String): List<CodeProjectRow>

    @Query("SELECT * FROM projects WHERE owner = :owner AND id = :id")
    suspend fun project(owner: String, id: String): CodeProjectRow?

    @Query("SELECT * FROM revisions WHERE owner = :owner AND projectId = :id ORDER BY position")
    suspend fun revisions(owner: String, id: String): List<CodeRevisionRow>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun putProject(row: CodeProjectRow)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun putRevisions(rows: List<CodeRevisionRow>)

    @Query("DELETE FROM revisions WHERE owner = :owner AND projectId = :id")
    suspend fun clearRevisions(owner: String, id: String)

    @Query("DELETE FROM projects WHERE owner = :owner AND id = :id")
    suspend fun deleteProject(owner: String, id: String)

    @Query("SELECT * FROM migrations WHERE name = :name")
    suspend fun migration(name: String): CodeMigrationRow?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun markMigration(row: CodeMigrationRow)
}

@Database(entities = [CodeProjectRow::class, CodeRevisionRow::class, CodeMigrationRow::class], version = 1, exportSchema = false)
internal abstract class CodeStudioDatabase : RoomDatabase() {
    abstract fun dao(): CodeStudioDao

    companion object {
        @Volatile private var instance: CodeStudioDatabase? = null
        fun get(context: Context): CodeStudioDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, CodeStudioDatabase::class.java, "orbit_code_studio.db")
                .build().also { instance = it }
        }
    }
}
