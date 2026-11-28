package hu.bbara.purefin.core.download

import androidx.media3.common.MediaItem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import java.util.UUID

/** A series with smart downloads enabled, with its smart episodes currently on the device. */
data class SmartDownloadSeriesInfo(
    val seriesId: UUID,
    val seriesName: String?,
    val count: Int,
    val episodesOnDevice: Int,
    val bytesOnDisk: Long,
)

data class DownloadStorageUsage(val usedBytes: Long, val freeBytes: Long)

interface MediaDownloadController {
    fun observeActiveDownloads(): Flow<Map<String, Float>>
    fun observeDownloadState(contentId: String): StateFlow<DownloadState>
    fun getCompletedDownloadMediaItem(contentId: String): MediaItem?
    suspend fun downloadMovie(movieId: UUID)
    suspend fun cancelDownload(movieId: UUID)
    suspend fun downloadEpisode(episodeId: UUID)
    suspend fun downloadEpisodes(episodeIds: List<UUID>)
    suspend fun cancelEpisodeDownload(episodeId: UUID)
    suspend fun enableSmartDownload(seriesId: UUID, count: Int)
    suspend fun deleteSmartDownloads(seriesId: UUID)
    suspend fun disableSmartDownload(seriesId: UUID, deleteEpisodes: Boolean)
    fun isSmartDownloadEnabled(seriesId: UUID): Flow<Boolean>
    suspend fun getSmartDownloadCount(seriesId: UUID): Int?
    fun observeSmartDownloadSeries(): Flow<List<SmartDownloadSeriesInfo>>
    fun observeStorageUsage(): Flow<DownloadStorageUsage>

    /** Bytes on disk (or expected size while downloading) of one download, or null if unknown. */
    fun getDownloadedBytes(contentId: String): Long?

    /** Estimated size of the next [count] episodes smart sync would queue, or null if unknown. */
    suspend fun estimateSmartDownloadBytes(seriesId: UUID, count: Int): Long?
    suspend fun syncSmartDownloads()

    /** Syncs the smart downloads of the episode's series, if it has smart downloads enabled. */
    suspend fun syncSmartDownloadsForEpisode(episodeId: UUID)
}
