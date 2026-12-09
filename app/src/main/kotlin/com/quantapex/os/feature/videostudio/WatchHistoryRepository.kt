package com.quantapex.os.feature.videostudio

import com.quantapex.os.core.database.QuantApexDao
import com.quantapex.os.core.database.WatchHistoryEntity
import com.quantapex.os.core.model.LectureIndexItem
import kotlinx.coroutines.flow.Flow

/**
 * Local Room-backed Watch History & Resume Repository.
 * Abstracts DAO access from UI/ViewModel layers per clean Room repository guidelines.
 */
class WatchHistoryRepository(
    private val dao: QuantApexDao
) {
    fun observeHistory(): Flow<List<WatchHistoryEntity>> = dao.observeWatchHistory()

    fun observeContinueWatching(): Flow<List<WatchHistoryEntity>> = dao.observeContinueWatching()

    suspend fun getProgress(lectureId: String): WatchHistoryEntity? = dao.getWatchHistoryById(lectureId)

    suspend fun recordProgress(
        lecture: LectureIndexItem,
        positionSec: Float,
        durationSec: Float,
        forceCompleted: Boolean = false
    ) {
        val safePos = positionSec.coerceAtLeast(0f)
        val safeDur = durationSec.coerceAtLeast(0f)
        val isCompleted = forceCompleted || (safeDur > 30f && (safePos / safeDur) >= 0.92f)
        dao.upsertWatchHistory(
            WatchHistoryEntity(
                lectureId = lecture.id,
                youtubeId = lecture.youtubeId,
                title = lecture.title,
                institution = lecture.institution,
                instructor = lecture.instructor,
                trackName = lecture.track.shortTag,
                positionSec = if (isCompleted && safeDur > 0f) safeDur else safePos,
                durationSec = safeDur,
                lastWatchedEpochMs = System.currentTimeMillis(),
                completed = isCompleted
            )
        )
    }

    suspend fun removeEntry(lectureId: String) = dao.deleteWatchHistory(lectureId)

    suspend fun clearAll() = dao.clearWatchHistory()
}
