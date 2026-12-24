package hu.bbara.purefin.data.offline.room.offline

import androidx.room.withTransaction
import hu.bbara.purefin.data.offline.withoutPlaceholder
import hu.bbara.purefin.data.offline.room.dao.EpisodeDao
import hu.bbara.purefin.data.offline.room.dao.MovieDao
import hu.bbara.purefin.data.offline.room.dao.SeasonDao
import hu.bbara.purefin.data.offline.room.dao.SeriesDao
import hu.bbara.purefin.data.offline.room.dao.SubtitleDao
import hu.bbara.purefin.data.offline.room.entity.EpisodeEntity
import hu.bbara.purefin.data.offline.room.entity.MovieEntity
import hu.bbara.purefin.data.offline.room.entity.SeasonEntity
import hu.bbara.purefin.data.offline.room.entity.SeriesEntity
import hu.bbara.purefin.data.offline.room.entity.SubtitleEntity
import hu.bbara.purefin.model.DownloadedSubtitle
import hu.bbara.purefin.model.Episode
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.model.Season
import hu.bbara.purefin.model.Series
import hu.bbara.purefin.model.UNCATEGORIZED_LABEL
import hu.bbara.purefin.model.isUncategorizedSeason
import hu.bbara.purefin.model.uncategorizedSeasonId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Singleton

@Singleton
class OfflineRoomMediaLocalDataSource(
    private val database: OfflineMediaDatabase,
    private val movieDao: MovieDao,
    private val seriesDao: SeriesDao,
    private val seasonDao: SeasonDao,
    private val episodeDao: EpisodeDao,
    private val subtitleDao: SubtitleDao,
) {

    val moviesFlow: Flow<Map<UUID, Movie>> = movieDao.observeAll()
        .map { entities -> entities.associate { it.id to it.toDomain() } }

    val seriesFlow: Flow<Map<UUID, Series>> = seriesDao.observeAll()
        .map { entities ->
            entities.associate { it.id to it.toDomain(seasons = emptyList()) }
        }

    val episodesFlow: Flow<Map<UUID, Episode>> = episodeDao.observeAll()
        .map { entities -> entities.associate { it.id to it.toDomain() } }

    // Full content Flow for series detail screen (scoped to one series)
    fun observeSeriesWithContent(seriesId: UUID): Flow<Series?> =
        seriesDao.observeWithContent(seriesId).map { relation ->
            relation?.let {
                it.series.toDomain(
                    seasons = it.seasons.sortedBy { swe -> swe.season.index }.map { swe ->
                        swe.season.toDomain(
                            episodes = swe.episodes.sortedBy { ep -> ep.index }.map { ep -> ep.toDomain() }
                        )
                    }
                )
            }
        }

    suspend fun saveMovies(movies: List<Movie>) {
        database.withTransaction {
            movieDao.upsertAll(movies.map { it.toEntity() })
        }
    }

    suspend fun saveSeries(seriesList: List<Series>) {
        database.withTransaction {
            seriesDao.upsertAll(seriesList.map { it.toEntity() })
        }
    }

    suspend fun saveSeriesContent(series: Series) {
        database.withTransaction {
            // First ensure the series exists before adding seasons/episodes/cast
            seriesDao.upsert(series.toEntity())

            episodeDao.deleteBySeriesId(series.id)
            seasonDao.deleteBySeriesId(series.id)

            series.seasons.forEach { season ->
                seasonDao.upsert(season.toEntity())
                season.episodes.forEach { episode ->
                    episodeDao.upsert(episode.toEntity())
                }
            }

            if (series.uncategorizedEpisodes.isNotEmpty()) {
                val unwatched = series.uncategorizedEpisodes.count { !it.watched }
                val sentinelSeason = Season(
                    id = uncategorizedSeasonId(series.id),
                    seriesId = series.id,
                    name = UNCATEGORIZED_LABEL,
                    index = 0,
                    unwatchedEpisodeCount = unwatched,
                    episodeCount = series.uncategorizedEpisodes.size,
                    episodes = series.uncategorizedEpisodes,
                )
                seasonDao.upsert(sentinelSeason.toEntity())
                series.uncategorizedEpisodes.forEach { episode ->
                    episodeDao.upsert(episode.toEntity())
                }
            }
        }
    }

    suspend fun saveSeason(season: Season) {
        database.withTransaction {
            seriesDao.getById(season.seriesId)
                ?: throw RuntimeException("Cannot add season without series. Season: $season")
            seasonDao.upsert(season.toEntity())
        }
    }

    suspend fun saveEpisode(episode: Episode) {
        database.withTransaction {
            seriesDao.getById(episode.seriesId)
                ?: throw RuntimeException("Cannot add episode without series. Episode: $episode")

            if (isUncategorizedSeason(episode.seasonId, episode.seriesId) && seasonDao.getById(episode.seasonId) == null) {
                seasonDao.upsert(
                    SeasonEntity(
                        id = episode.seasonId,
                        seriesId = episode.seriesId,
                        name = UNCATEGORIZED_LABEL,
                        index = 0,
                        unwatchedEpisodeCount = 0,
                        episodeCount = 0,
                    )
                )
            }

            episodeDao.upsert(episode.toEntity())
        }
    }

    suspend fun deleteEpisodeAndCleanup(episodeId: UUID) {
        database.withTransaction {
            val episode = episodeDao.getById(episodeId) ?: return@withTransaction
            episodeDao.deleteById(episodeId)

            val remainingEpisodesInSeason = episodeDao.countBySeasonId(episode.seasonId)
            if (remainingEpisodesInSeason == 0) {
                seasonDao.deleteById(episode.seasonId)

                val remainingSeasonsInSeries = seasonDao.countBySeriesId(episode.seriesId)
                if (remainingSeasonsInSeries == 0) {
                    seriesDao.deleteById(episode.seriesId)
                }
            }
        }
    }

    suspend fun getMovies(): List<Movie> {
        val movies = movieDao.getAll()
        return movies.map { entity ->
            entity.toDomain()
        }
    }

    suspend fun getMovie(id: UUID): Movie? {
        val entity = movieDao.getById(id) ?: return null
        return entity.toDomain()
    }

    suspend fun getSeries(): List<Series> {
        return seriesDao.getAll().mapNotNull { entity -> getSeriesInternal(entity.id, includeContent = false) }
    }

    suspend fun getSeriesBasic(id: UUID): Series? = getSeriesInternal(id, includeContent = false)

    suspend fun getSeriesWithContent(id: UUID): Series? = getSeriesInternal(id, includeContent = true)

    private suspend fun getSeriesInternal(id: UUID, includeContent: Boolean): Series? {
        val entity = seriesDao.getById(id) ?: return null
        val seasons = if (includeContent) {
            seasonDao.getBySeriesId(id).map { seasonEntity ->
                val episodes = episodeDao.getBySeasonId(seasonEntity.id).map { episodeEntity ->
                    episodeEntity.toDomain()
                }
                seasonEntity.toDomain(episodes)
            }
        } else emptyList()
        return entity.toDomain(seasons)
    }

    suspend fun getSeason(seriesId: UUID, seasonId: UUID): Season? {
        val seasonEntity = seasonDao.getById(seasonId) ?: return null
        val episodes = episodeDao.getBySeasonId(seasonId).map { episodeEntity ->
            episodeEntity.toDomain()
        }
        return seasonEntity.toDomain(episodes)
    }

    suspend fun getSeason(seasonId: UUID): Season? {
        val seasonEntity = seasonDao.getById(seasonId) ?: return null
        val episodes = episodeDao.getBySeasonId(seasonId).map { episodeEntity ->
            episodeEntity.toDomain()
        }
        return seasonEntity.toDomain(episodes)
    }

    suspend fun getSeasons(seriesId: UUID): List<Season> {
        return seasonDao.getBySeriesId(seriesId)
            .filter { !isUncategorizedSeason(it.id, seriesId) }
            .map { seasonEntity ->
                val episodes = episodeDao.getBySeasonId(seasonEntity.id).map { episodeEntity ->
                    episodeEntity.toDomain()
                }
                seasonEntity.toDomain(episodes)
            }
    }

    suspend fun getEpisode(seriesId: UUID, seasonId: UUID, episodeId: UUID): Episode? {
        val episodeEntity = episodeDao.getById(episodeId) ?: return null
        return episodeEntity.toDomain()
    }

    suspend fun getEpisodeById(episodeId: UUID): Episode? {
        val episodeEntity = episodeDao.getById(episodeId) ?: return null
        return episodeEntity.toDomain()
    }

    suspend fun updateWatchProgress(mediaId: UUID, progress: Double?, watched: Boolean) {
        movieDao.getById(mediaId)?.let {
            movieDao.updateProgress(mediaId, progress, watched)
            return
        }

        episodeDao.getById(mediaId)?.let { episode ->
            database.withTransaction {
                episodeDao.updateProgress(mediaId, progress, watched)
                val seasonUnwatched = episodeDao.countUnwatchedBySeason(episode.seasonId)
                seasonDao.updateUnwatchedCount(episode.seasonId, seasonUnwatched)
                val seriesUnwatched = episodeDao.countUnwatchedBySeries(episode.seriesId)
                seriesDao.updateUnwatchedCount(episode.seriesId, seriesUnwatched)
            }
        }
    }

    suspend fun getEpisodesBySeries(seriesId: UUID): List<Episode> {
        return episodeDao.getBySeriesId(seriesId).map { episodeEntity ->
            episodeEntity.toDomain()
        }
    }

    suspend fun deleteMovie(movieId: UUID) {
        movieDao.deleteById(movieId)
    }

    suspend fun saveSubtitles(mediaId: UUID, subtitles: List<DownloadedSubtitle>) {
        database.withTransaction {
            subtitleDao.upsertAll(subtitles.map { it.toEntity(mediaId) })
        }
    }

    suspend fun getSubtitles(mediaId: UUID): List<DownloadedSubtitle> {
        return subtitleDao.getByMediaId(mediaId).map { it.toDomain() }
    }

    suspend fun deleteSubtitles(mediaId: UUID) {
        subtitleDao.deleteByMediaId(mediaId)
    }

    private fun Movie.toEntity() = MovieEntity(
        id = id,
        libraryId = libraryId,
        title = title,
        progress = progress,
        watched = watched,
        year = year,
        rating = rating,
        runtime = runtime,
        format = format,
        synopsis = synopsis,
        imageUrlPrefix = imageUrlPrefix
    )

    private fun Series.toEntity() = SeriesEntity(
        id = id,
        libraryId = libraryId,
        name = name,
        synopsis = synopsis,
        year = year,
        imageUrlPrefix = imageUrlPrefix,
        unwatchedEpisodeCount = unwatchedEpisodeCount,
        seasonCount = seasonCount
    )

    private fun Season.toEntity() = SeasonEntity(
        id = id,
        seriesId = seriesId,
        name = name,
        index = index,
        unwatchedEpisodeCount = unwatchedEpisodeCount,
        episodeCount = episodeCount
    )

    private fun Episode.toEntity() = EpisodeEntity(
        id = id,
        seriesId = seriesId,
        seriesName = seriesName,
        seasonId = seasonId,
        seasonIndex = seasonIndex,
        index = index,
        title = title,
        synopsis = synopsis,
        releaseDate = releaseDate,
        rating = rating,
        runtime = runtime,
        progress = progress,
        watched = watched,
        format = format,
        imageUrlPrefix = imageUrlPrefix
    )

    private fun MovieEntity.toDomain() = Movie(
        id = id,
        libraryId = libraryId,
        title = title,
        progress = progress,
        watched = watched,
        year = year,
        rating = rating.withoutPlaceholder(),
        runtime = runtime,
        format = format,
        synopsis = synopsis.withoutPlaceholder(),
        imageUrlPrefix = imageUrlPrefix,
        cast = emptyList()
    )

    private fun SeriesEntity.toDomain(seasons: List<Season>): Series {
        val (realSeasons, sentinelSeason) = seasons.partition { !isUncategorizedSeason(it.id, this.id) }
        val uncategorizedEpisodes = sentinelSeason.flatMap { it.episodes }
        return Series(
            id = id,
            libraryId = libraryId,
            name = name,
            synopsis = synopsis.withoutPlaceholder(),
            year = year,
            imageUrlPrefix = imageUrlPrefix,
            unwatchedEpisodeCount = unwatchedEpisodeCount,
            seasonCount = seasonCount,
            seasons = realSeasons,
            uncategorizedEpisodes = uncategorizedEpisodes,
            cast = emptyList(),
        )
    }

    private fun SeasonEntity.toDomain(episodes: List<Episode>) = Season(
        id = id,
        seriesId = seriesId,
        name = name,
        index = index,
        unwatchedEpisodeCount = unwatchedEpisodeCount,
        episodeCount = episodeCount,
        episodes = episodes
    )

    private fun EpisodeEntity.toDomain() = Episode(
        id = id,
        seriesId = seriesId,
        seriesName = seriesName,
        seasonId = seasonId,
        seasonIndex = seasonIndex,
        index = index,
        title = title,
        synopsis = synopsis.withoutPlaceholder(),
        releaseDate = releaseDate,
        rating = rating.withoutPlaceholder(),
        runtime = runtime,
        progress = progress,
        watched = watched,
        format = format,
        imageUrlPrefix = imageUrlPrefix,
        cast = emptyList()
    )

    private fun DownloadedSubtitle.toEntity(mediaId: UUID) = SubtitleEntity(
        mediaId = mediaId,
        index = index,
        language = language,
        label = label,
        mimeType = mimeType,
        forced = forced,
        defaultTrack = defaultTrack,
        localFilePath = localFilePath,
    )

    private fun SubtitleEntity.toDomain() = DownloadedSubtitle(
        index = index,
        language = language,
        label = label,
        mimeType = mimeType,
        forced = forced,
        defaultTrack = defaultTrack,
        localFilePath = localFilePath,
    )
}
