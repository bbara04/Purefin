package hu.bbara.purefin.data.offline.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import hu.bbara.purefin.data.offline.room.entity.SmartDownloadEntity
import hu.bbara.purefin.data.offline.room.entity.SmartDownloadEpisodeEntity
import hu.bbara.purefin.data.offline.room.entity.SmartDownloadSkipEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

@Dao
interface SmartDownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: SmartDownloadEntity)

    @Query("DELETE FROM smart_downloads WHERE seriesId = :seriesId")
    suspend fun delete(seriesId: UUID)

    @Query("SELECT * FROM smart_downloads")
    suspend fun getAll(): List<SmartDownloadEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM smart_downloads WHERE seriesId = :seriesId)")
    suspend fun exists(seriesId: UUID): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM smart_downloads WHERE seriesId = :seriesId)")
    fun observe(seriesId: UUID): Flow<Boolean>

    @Query("SELECT count FROM smart_downloads WHERE seriesId = :seriesId")
    suspend fun getCount(seriesId: UUID): Int?

    @Query("SELECT * FROM smart_downloads")
    fun observeAll(): Flow<List<SmartDownloadEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSkip(entity: SmartDownloadSkipEntity)

    @Query("SELECT episodeId FROM smart_download_skips WHERE seriesId = :seriesId")
    suspend fun getSkippedEpisodeIds(seriesId: UUID): List<UUID>

    @Query("DELETE FROM smart_download_skips WHERE seriesId = :seriesId")
    suspend fun deleteSkips(seriesId: UUID)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSmartEpisodes(entities: List<SmartDownloadEpisodeEntity>)

    @Query("SELECT episodeId FROM smart_download_episodes WHERE seriesId = :seriesId")
    suspend fun getSmartEpisodeIds(seriesId: UUID): List<UUID>

    @Query("DELETE FROM smart_download_episodes WHERE episodeId = :episodeId")
    suspend fun deleteSmartEpisode(episodeId: UUID)

    @Query("DELETE FROM smart_download_episodes WHERE seriesId = :seriesId")
    suspend fun deleteSmartEpisodes(seriesId: UUID)
}
