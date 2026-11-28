package hu.bbara.purefin.core.data

import hu.bbara.purefin.model.Episode
import hu.bbara.purefin.model.ExternalSubtitle
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.model.Season
import hu.bbara.purefin.model.Series
import java.time.Instant
import java.util.UUID

interface DownloadMediaSourceResolver {
    suspend fun resolveMovieDownload(movieId: UUID): MovieDownloadSource?
    suspend fun resolveEpisodeDownload(episodeId: UUID): EpisodeDownloadSource?
    suspend fun isEpisodeWatched(episodeId: UUID): Boolean

    /** Series id of an episode, or null if the item is not an episode. */
    suspend fun getEpisodeSeriesId(episodeId: UUID): UUID?

    /** When the episode was played to completion, or null if it is not watched. */
    suspend fun getEpisodeWatchedAt(episodeId: UUID): Instant?
    suspend fun getUnwatchedEpisodeIds(
        seriesId: UUID,
        excludedEpisodeIds: Set<UUID>,
        limit: Int,
    ): List<UUID>
}

data class MovieDownloadSource(
    val movie: Movie,
    val playbackUrl: String,
    val customCacheKey: String?,
    val subtitles: List<ExternalSubtitle> = emptyList(),
)

data class EpisodeDownloadSource(
    val episode: Episode,
    val series: Series,
    val season: Season,
    val playbackUrl: String,
    val customCacheKey: String?,
    val subtitles: List<ExternalSubtitle> = emptyList(),
    val estimatedBytes: Long? = null,
)
