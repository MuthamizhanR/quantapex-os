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
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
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

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val lectureId: String,
    val youtubeId: String,
    val title: String,
    val institution: String,
    val instructor: String,
    val trackName: String,
    val positionSec: Float,
    val durationSec: Float,
    val lastWatchedEpochMs: Long,
    val completed: Boolean
)

@Entity(tableName = "lecture_user_edits")
data class LectureUserEditEntity(
    @PrimaryKey val lectureId: String,
    val customTitle: String,
    val customInstitution: String,
    val customInstructor: String,
    val customYoutubeIdOrUrl: String,
    val customSummary: String,
    val customNotesMarkdown: String,
    val customPythonCode: String,
    val cachedLocalStreamPath: String?,
    val updatedEpochMs: Long
)

@Entity(tableName = "saved_python_scripts")
data class SavedPythonScriptEntity(
    @PrimaryKey val scriptId: String,
    val title: String,
    val code: String,
    val updatedEpochMs: Long
)

@Entity(tableName = "user_workspace_edits")
data class UserWorkspaceEditEntity(
    @PrimaryKey val itemKey: String,
    val sectionTag: String,
    val title: String,
    val contentOrJson: String,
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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertScoutArticle(item: ScoutArticleEntity)

    @Query("DELETE FROM scout_articles WHERE id = :id")
    suspend fun deleteScoutArticle(id: String)

    @Query("SELECT * FROM spen_notes ORDER BY updatedEpochMs DESC")
    fun observeSPenNotes(): Flow<List<SPenNoteMetaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSPenNote(meta: SPenNoteMetaEntity)

    @Query("DELETE FROM spen_notes WHERE noteId = :noteId")
    suspend fun deleteSPenNote(noteId: String)

    @Query("SELECT * FROM watch_history ORDER BY lastWatchedEpochMs DESC")
    fun observeWatchHistory(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE completed = 0 AND positionSec > 3.0 ORDER BY lastWatchedEpochMs DESC LIMIT 12")
    fun observeContinueWatching(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE lectureId = :lectureId LIMIT 1")
    suspend fun getWatchHistoryById(lectureId: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWatchHistory(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE lectureId = :lectureId")
    suspend fun deleteWatchHistory(lectureId: String)

    @Query("DELETE FROM watch_history")
    suspend fun clearWatchHistory()

    @Query("SELECT * FROM lecture_user_edits")
    fun observeAllLectureEdits(): Flow<List<LectureUserEditEntity>>

    @Query("SELECT * FROM lecture_user_edits WHERE lectureId = :lectureId LIMIT 1")
    fun observeLectureEdit(lectureId: String): Flow<LectureUserEditEntity?>

    @Query("SELECT * FROM lecture_user_edits WHERE lectureId = :lectureId LIMIT 1")
    suspend fun getLectureEdit(lectureId: String): LectureUserEditEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLectureEdit(entity: LectureUserEditEntity)

    @Query("DELETE FROM lecture_user_edits WHERE lectureId = :lectureId")
    suspend fun deleteLectureEdit(lectureId: String)

    @Query("SELECT * FROM saved_python_scripts ORDER BY updatedEpochMs DESC")
    fun observeSavedPythonScripts(): Flow<List<SavedPythonScriptEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSavedPythonScript(entity: SavedPythonScriptEntity)

    @Query("DELETE FROM saved_python_scripts WHERE scriptId = :scriptId")
    suspend fun deleteSavedPythonScript(scriptId: String)

    @Query("SELECT * FROM user_workspace_edits WHERE sectionTag = :sectionTag ORDER BY updatedEpochMs DESC")
    fun observeWorkspaceEditsBySection(sectionTag: String): Flow<List<UserWorkspaceEditEntity>>

    @Query("SELECT * FROM user_workspace_edits WHERE itemKey = :itemKey LIMIT 1")
    fun observeWorkspaceEdit(itemKey: String): Flow<UserWorkspaceEditEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkspaceEdit(entity: UserWorkspaceEditEntity)

    @Query("DELETE FROM user_workspace_edits WHERE itemKey = :itemKey")
    suspend fun deleteWorkspaceEdit(itemKey: String)
}

@Database(
    entities = [
        BookmarkEntity::class,
        LabCompletionEntity::class,
        TestAttemptEntity::class,
        ScoutArticleEntity::class,
        SPenNoteMetaEntity::class,
        WatchHistoryEntity::class,
        LectureUserEditEntity::class,
        SavedPythonScriptEntity::class,
        UserWorkspaceEditEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class QuantApexDatabase : RoomDatabase() {
    abstract fun dao(): QuantApexDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `watch_history` (
                        `lectureId` TEXT NOT NULL,
                        `youtubeId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `institution` TEXT NOT NULL,
                        `instructor` TEXT NOT NULL,
                        `trackName` TEXT NOT NULL,
                        `positionSec` REAL NOT NULL,
                        `durationSec` REAL NOT NULL,
                        `lastWatchedEpochMs` INTEGER NOT NULL,
                        `completed` INTEGER NOT NULL,
                        PRIMARY KEY(`lectureId`)
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `lecture_user_edits` (
                        `lectureId` TEXT NOT NULL,
                        `customTitle` TEXT NOT NULL,
                        `customInstitution` TEXT NOT NULL,
                        `customInstructor` TEXT NOT NULL,
                        `customYoutubeIdOrUrl` TEXT NOT NULL,
                        `customSummary` TEXT NOT NULL,
                        `customNotesMarkdown` TEXT NOT NULL,
                        `customPythonCode` TEXT NOT NULL,
                        `cachedLocalStreamPath` TEXT,
                        `updatedEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`lectureId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `saved_python_scripts` (
                        `scriptId` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `updatedEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`scriptId`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `user_workspace_edits` (
                        `itemKey` TEXT NOT NULL,
                        `sectionTag` TEXT NOT NULL,
                        `title` TEXT NOT NULL,
                        `contentOrJson` TEXT NOT NULL,
                        `updatedEpochMs` INTEGER NOT NULL,
                        PRIMARY KEY(`itemKey`)
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var instance: QuantApexDatabase? = null

        fun getInstance(context: Context): QuantApexDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    QuantApexDatabase::class.java,
                    "quantapex_os.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { instance = it }
            }
        }
    }
}
