package com.quantapex.os.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val itemId: String,
    val itemType: String,
    val title: String,
    val savedEpochMs: Long
)

@Entity(tableName = "lab_completions")
data class LabCompletionEntity(
    @PrimaryKey val lectureId: String,
    val completed: Boolean
)

@Entity(tableName = "test_attempts")
data class TestAttemptEntity(
    @PrimaryKey(autoGenerate = true) val attemptId: Long = 0,
    val moduleId: String,
    val moduleTitle: String,
    val correctCount: Int,
    val totalCount: Int,
    val completedEpochMs: Long
)

@Entity(tableName = "scout_articles")
data class ScoutArticleEntity(
    @PrimaryKey val id: String,
    val source: String,
    val title: String,
    val authorsOrOwner: String,
    val summaryOrMarkdown: String,
    val url: String,
    val tagsCsv: String,
    val fetchedEpochMs: Long
)

@Entity(tableName = "spen_notes")
data class SPenNoteMetaEntity(
    @PrimaryKey val noteId: String,
    val title: String,
    val linkedContextId: String?,
    val filePath: String,
    val updatedEpochMs: Long
)

@Dao
interface QuantApexDao {
    @Query("SELECT * FROM bookmarks ORDER BY savedEpochMs DESC")
    fun observeBookmarks(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBookmark(entity: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE itemId = :itemId")
    suspend fun deleteBookmark(itemId: String)

    @Query("SELECT * FROM lab_completions")
    fun observeLabCompletions(): Flow<List<LabCompletionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun setLabCompleted(entity: LabCompletionEntity)

    @Query("SELECT * FROM test_attempts ORDER BY completedEpochMs DESC LIMIT 50")
    fun observeRecentTestAttempts(): Flow<List<TestAttemptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTestAttempt(attempt: TestAttemptEntity)

    @Query("SELECT * FROM scout_articles ORDER BY fetchedEpochMs DESC")
    fun observeScoutArticles(): Flow<List<ScoutArticleEntity>>

    @Query("SELECT * FROM scout_articles WHERE source = :source ORDER BY fetchedEpochMs DESC")
    fun observeScoutBySource(source: String): Flow<List<ScoutArticleEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScoutArticles(items: List<ScoutArticleEntity>)

    @Query("SELECT * FROM spen_notes ORDER BY updatedEpochMs DESC")
    fun observeSPenNotes(): Flow<List<SPenNoteMetaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSPenNote(meta: SPenNoteMetaEntity)

    @Query("DELETE FROM spen_notes WHERE noteId = :noteId")
    suspend fun deleteSPenNote(noteId: String)
}

@Database(
    entities = [
        BookmarkEntity::class,
        LabCompletionEntity::class,
        TestAttemptEntity::class,
        ScoutArticleEntity::class,
        SPenNoteMetaEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class QuantApexDatabase : RoomDatabase() {
    abstract fun dao(): QuantApexDao

    companion object {
        @Volatile
        private var instance: QuantApexDatabase? = null

        fun getInstance(context: Context): QuantApexDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuantApexDatabase::class.java,
                    "quantapex_os.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
