package hu.bbara.purefin.data.offline

import hu.bbara.purefin.core.data.SmartDownloadSeries
import hu.bbara.purefin.core.data.SmartDownloadStore
import hu.bbara.purefin.data.offline.room.dao.SmartDownloadDao
import hu.bbara.purefin.data.offline.room.entity.SmartDownloadEntity
import hu.bbara.purefin.data.offline.room.entity.SmartDownloadEpisodeEntity
import hu.bbara.purefin.data.offline.room.entity.SmartDownloadSkipEntity
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@Singleton
class RoomSmartDownloadStore @Inject constructor(
    private val smartDownloadDao: SmartDownloadDao,
) : SmartDownloadStore {
    override suspend fun enable(seriesId: UUID, count: Int) {
        smartDownloadDao.insert(SmartDownloadEntity(seriesId, count))
    }

    override suspend fun disable(seriesId: UUID) {
        smartDownloadDao.delete(seriesId)
        smartDownloadDao.deleteSkips(seriesId)
        smartDownloadDao.deleteSmartEpisodes(seriesId)
    }

    override fun observe(seriesId: UUID): Flow<Boolean> {
        return smartDownloadDao.observe(seriesId)
    }

    override fun observeAll(): Flow<List<SmartDownloadSeries>> {
        return smartDownloadDao.observeAll().map { entities ->
            entities.map { SmartDownloadSeries(it.seriesId, it.count) }
        }
    }

    override suspend fun getEnabledSeriesIds(): List<UUID> {
        return smartDownloadDao.getAll().map { it.seriesId }
    }

    override suspend fun getCount(seriesId: UUID): Int? {
        return smartDownloadDao.getCount(seriesId)
    }

    override suspend fun addSkippedEpisode(seriesId: UUID, episodeId: UUID) {
        smartDownloadDao.insertSkip(SmartDownloadSkipEntity(seriesId, episodeId))
    }

    override suspend fun getSkippedEpisodeIds(seriesId: UUID): Set<UUID> {
        return smartDownloadDao.getSkippedEpisodeIds(seriesId).toSet()
    }

    override suspend fun markSmartEpisodes(seriesId: UUID, episodeIds: List<UUID>) {
        smartDownloadDao.insertSmartEpisodes(episodeIds.map { SmartDownloadEpisodeEntity(seriesId, it) })
    }

    override suspend fun unmarkSmartEpisode(episodeId: UUID) {
        smartDownloadDao.deleteSmartEpisode(episodeId)
    }

    override suspend fun getSmartEpisodeIds(seriesId: UUID): Set<UUID> {
        return smartDownloadDao.getSmartEpisodeIds(seriesId).toSet()
    }
}
