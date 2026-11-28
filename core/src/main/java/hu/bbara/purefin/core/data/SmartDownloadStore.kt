package hu.bbara.purefin.core.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** A series with smart downloads enabled and the number of episodes it keeps downloaded. */
data class SmartDownloadSeries(val seriesId: UUID, val count: Int)

interface SmartDownloadStore {
    suspend fun enable(seriesId: UUID, count: Int)
    suspend fun disable(seriesId: UUID)
    fun observe(seriesId: UUID): Flow<Boolean>
    fun observeAll(): Flow<List<SmartDownloadSeries>>
    suspend fun getEnabledSeriesIds(): List<UUID>
    suspend fun getCount(seriesId: UUID): Int?

    /** Episodes the user removed from a smart-enabled series; sync must not queue them again. */
    suspend fun addSkippedEpisode(seriesId: UUID, episodeId: UUID)
    suspend fun getSkippedEpisodeIds(seriesId: UUID): Set<UUID>

    /** Episodes queued by smart sync (SMART source). Everything else downloaded is MANUAL. */
    suspend fun markSmartEpisodes(seriesId: UUID, episodeIds: List<UUID>)
    suspend fun unmarkSmartEpisode(episodeId: UUID)
    suspend fun getSmartEpisodeIds(seriesId: UUID): Set<UUID>

    companion object {
        const val DEFAULT_SMART_DOWNLOAD_COUNT = 5
    }
}