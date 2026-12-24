package hu.bbara.purefin.data.jellyfin.download

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.data.DownloadMediaSourceResolver
import hu.bbara.purefin.core.data.EpisodeDownloadSource
import hu.bbara.purefin.core.data.MovieDownloadSource
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.data.converter.toEpisode
import hu.bbara.purefin.data.converter.toMovie
import hu.bbara.purefin.data.converter.toSeason
import hu.bbara.purefin.data.converter.toSeries
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import hu.bbara.purefin.data.jellyfin.playback.JellyfinPlaybackResolver
import hu.bbara.purefin.data.jellyfin.playback.PlaybackSource
import hu.bbara.purefin.data.jellyfin.playback.SubtitleConfigurationMapper
import hu.bbara.purefin.data.jellyfin.playback.playbackCustomCacheKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JellyfinDownloadMediaSourceResolver @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val userSessionRepository: UserSessionRepository,
    private val jellyfinPlaybackResolver: JellyfinPlaybackResolver,
    private val subtitleConfigurationMapper: SubtitleConfigurationMapper,
    @ApplicationContext private val context: Context,
) : DownloadMediaSourceResolver {
    override suspend fun resolveMovieDownload(movieId: UUID): MovieDownloadSource? = withContext(Dispatchers.IO) {
        val serverUrl = userSessionRepository.serverUrl.first().trim()
        if (serverUrl.isBlank()) {
            return@withContext null
        }

        val playbackSource = jellyfinPlaybackResolver.getPlaybackSource(movieId) ?: return@withContext null
        val itemInfo = jellyfinApiClient.getItemInfo(movieId) ?: return@withContext null

        val movie = itemInfo.toMovie(context, serverUrl) ?: return@withContext null

        val subtitles = subtitleConfigurationMapper.extractExternalSubtitles(
            mediaSource = playbackSource.mediaSource,
            serverUrl = serverUrl,
        )

        MovieDownloadSource(
            movie = movie,
            playbackUrl = playbackSource.directPlayUrl,
            customCacheKey = playbackSource.downloadCustomCacheKey(movieId),
            subtitles = subtitles,
        )
    }

    override suspend fun resolveEpisodeDownload(episodeId: UUID): EpisodeDownloadSource? = withContext(Dispatchers.IO) {
        val serverUrl = userSessionRepository.serverUrl.first().trim()
        if (serverUrl.isBlank()) {
            return@withContext null
        }

        val playbackSource = jellyfinPlaybackResolver.getPlaybackSource(episodeId) ?: return@withContext null
        val episodeDto = jellyfinApiClient.getItemInfo(episodeId) ?: return@withContext null
        val episode = episodeDto.toEpisode(context, serverUrl)
        val series = jellyfinApiClient.getItemInfo(episode.seriesId)?.toSeries(context, serverUrl) ?: return@withContext null
        val season = jellyfinApiClient.getItemInfo(episode.seasonId)?.toSeason(context) ?: return@withContext null

        val subtitles = subtitleConfigurationMapper.extractExternalSubtitles(
            mediaSource = playbackSource.mediaSource,
            serverUrl = serverUrl,
        )

        EpisodeDownloadSource(
            episode = episode,
            series = series,
            season = season,
            playbackUrl = playbackSource.directPlayUrl,
            customCacheKey = playbackSource.downloadCustomCacheKey(episodeId),
            subtitles = subtitles,
            estimatedBytes = playbackSource.estimatedBytes(),
        )
    }

    override suspend fun isEpisodeWatched(episodeId: UUID): Boolean {
        return jellyfinApiClient.getItemInfo(episodeId)?.userData?.played == true
    }

    override suspend fun getEpisodeSeriesId(episodeId: UUID): UUID? {
        return jellyfinApiClient.getItemInfo(episodeId)?.seriesId
    }

    override suspend fun getEpisodeWatchedAt(episodeId: UUID): Instant? {
        val userData = jellyfinApiClient.getItemInfo(episodeId)?.userData ?: return null
        if (userData.played != true) return null
        return userData.lastPlayedDate?.toInstant(ZoneOffset.UTC) ?: Instant.now()
    }

    override suspend fun getUnwatchedEpisodeIds(
        seriesId: UUID,
        excludedEpisodeIds: Set<UUID>,
        limit: Int,
    ): List<UUID> = withContext(Dispatchers.IO) {
        if (limit <= 0) {
            return@withContext emptyList()
        }

        val seasons = jellyfinApiClient.getSeasons(seriesId)
        val episodes = buildList {
            seasons.forEach { season ->
                addAll(jellyfinApiClient.getEpisodesInSeason(seriesId, season.id))
            }
        }

        episodes
            .filter { episode ->
                episode.userData?.played != true && episode.id !in excludedEpisodeIds
            }
            .take(limit)
            .map { it.id }
    }

    private fun PlaybackSource.estimatedBytes(): Long? {
        mediaSource.size?.let { return it }
        val bitrate = mediaSource.bitrate ?: return null
        val runTimeTicks = mediaSource.runTimeTicks ?: return null
        val runTimeSeconds = runTimeTicks / TICKS_PER_SECOND
        return bitrate.toLong() * runTimeSeconds / 8
    }

    private fun PlaybackSource.downloadCustomCacheKey(mediaId: UUID): String? {
        return playbackCustomCacheKey(
            mediaId = mediaId.toString(),
            playbackUrl = directPlayUrl,
            playMethod = playbackReportContext.playMethod,
        )
    }

    private companion object {
        const val TICKS_PER_SECOND = 10_000_000L
    }
}
