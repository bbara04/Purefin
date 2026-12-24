package hu.bbara.purefin.data.catalog

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.concurrency.SingleFlight
import hu.bbara.purefin.core.data.LocalMediaRepository
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.data.converter.isUncategorizedEpisode
import hu.bbara.purefin.data.converter.toEpisode
import hu.bbara.purefin.data.converter.toMovie
import hu.bbara.purefin.data.converter.toSeason
import hu.bbara.purefin.data.converter.toSeries
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import hu.bbara.purefin.model.Episode
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.model.Series
import hu.bbara.purefin.model.isUncategorizedSeason
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class InMemoryLocalMediaRepository @Inject constructor(
    private val userSessionRepository: UserSessionRepository,
    private val jellyfinApiClient: JellyfinApiClient,
    private val singleFlight: SingleFlight,
    @ApplicationContext private val context: Context,
) : LocalMediaRepository {

    private val serverUrl = userSessionRepository.serverUrl

    private val moviesState = MutableStateFlow<Map<UUID, Movie>>(emptyMap())
    override val movies: StateFlow<Map<UUID, Movie>> = moviesState.asStateFlow()

    private val seriesState = MutableStateFlow<Map<UUID, Series>>(emptyMap())
    override val series: StateFlow<Map<UUID, Series>> = seriesState.asStateFlow()

    private val episodesState = MutableStateFlow<Map<UUID, Episode>>(emptyMap())
    override val episodes: StateFlow<Map<UUID, Episode>> = episodesState.asStateFlow()

    override suspend fun getMovie(id: UUID): Flow<Movie?> =
        moviesState.map { it[id] }.distinctUntilChanged()

    override suspend fun getSeries(id: UUID): Flow<Series?> =
        seriesState.map { it[id] }.distinctUntilChanged()

    override suspend fun getEpisode(id: UUID): Flow<Episode?> =
        episodesState.map { it[id] }.distinctUntilChanged()

    override suspend fun loadMovie(id: UUID) = singleFlight.run("LocalMedia:loadMovie:$id") {
        try {
            jellyfinApiClient.getItemInfo(id)?.let { item ->
                if (item.type != BaseItemKind.MOVIE) {
                    Timber.tag(TAG).d("Item is not an movie: ${item.type}")
                    return@run
                }
                val movie = item.toMovie(context, serverUrl.first()) ?: return@run
                moviesState.update { current -> current + (movie.id to movie) }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.tag(TAG).e(error, "Failed to load movie $id")
            throw error
        }
    }

    override suspend fun loadSeries(id: UUID) = singleFlight.run("LocalMedia:loadSeries:$id") {
        try {
            jellyfinApiClient.getItemInfo(id)?.let { item ->
                if (item.type != BaseItemKind.SERIES) {
                    Timber.tag(TAG).d("Item is not an series: ${item.type}")
                    return@run
                }
                val series = item.toSeries(context, serverUrl.first()) ?: return@run
                seriesState.update { current ->
                    val existing = current[series.id]
                    val merged = if (existing != null && existing.seasons.isNotEmpty() && series.seasons.isEmpty()) {
                        series.copy(
                            seasons = existing.seasons,
                            uncategorizedEpisodes = existing.uncategorizedEpisodes,
                        )
                    } else {
                        series
                    }
                    current + (series.id to merged)
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.tag(TAG).e(error, "Failed to load series $id")
            throw error
        }
    }

    override suspend fun loadEpisode(id: UUID) = singleFlight.run("LocalMedia:loadEpisode:$id") {
        try {
            jellyfinApiClient.getItemInfo(id)?.let { item ->
                if (item.type != BaseItemKind.EPISODE) {
                    Timber.tag(TAG).d("Item is not an episode: ${item.type}")
                    return@run
                }
                val episode = item.toEpisode(context, serverUrl.first())
                episodesState.update { current -> current + (episode.id to episode) }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.tag(TAG).e(error, "Failed to load episode $id")
            throw error
        }
    }

    override suspend fun refreshMovie(id: UUID) = singleFlight.run("LocalMedia:refreshMovie:$id") {
        val movie = requireNotNull(jellyfinApiClient.getItemInfo(id)?.toMovie(context, serverUrl.first())) {
            "Movie $id could not be refreshed"
        }
        moviesState.update { current -> current + (movie.id to movie) }
    }

    override suspend fun refreshEpisode(seriesId: UUID, episodeId: UUID) =
        singleFlight.run("LocalMedia:refreshEpisode:$episodeId") {
            val item = requireNotNull(jellyfinApiClient.getItemInfo(episodeId)) {
                "Episode $episodeId could not be refreshed"
            }
            val episode = item.toEpisode(context, serverUrl.first(), fallbackSeriesId = seriesId)
            if (seriesId in seriesState.value) {
                refreshSeries(seriesId)
            }
            episodesState.update { current -> current + (episode.id to episode) }
            updateLoadedSeriesEpisode(episode)
        }

    // Everything is fetched before the state is touched, so a failure keeps the existing data.
    override suspend fun refreshSeries(id: UUID) = singleFlight.run("LocalMedia:refreshSeries:$id") {
        val serverUrl = serverUrl.first()
        val series = requireNotNull(jellyfinApiClient.getItemInfo(id)?.toSeries(context, serverUrl)) {
            "Series $id could not be refreshed"
        }
        val loadedSeasons = seriesState.value[id]?.seasons.orEmpty()
        val seasons = if (loadedSeasons.isEmpty()) {
            emptyList()
        } else {
            jellyfinApiClient.getSeasons(id).mapNotNull { it.toSeason(context) }
        }
        val loadedSeasonIds = loadedSeasons.filter { it.episodes.isNotEmpty() }.map { it.id }.toSet()
        val items = seasons
            .filter { it.id in loadedSeasonIds }
            .associate { it.id to jellyfinApiClient.getEpisodesInSeason(id, it.id) }
        val toEpisodes = { dtos: List<BaseItemDto> ->
            dtos.map { it.toEpisode(context, serverUrl, fallbackSeriesId = id, fallbackSeriesName = series.name) }
        }
        val categorized = items.mapValues { (_, dtos) ->
            toEpisodes(dtos.filterNot { it.isUncategorizedEpisode() })
        }
        val uncategorized = toEpisodes(items.values.flatten().filter { it.isUncategorizedEpisode() })
            .distinctBy { it.id }

        seriesState.update { current ->
            val existing = current[id]
            val existingSeasonsById = existing?.seasons.orEmpty().associateBy { it.id }
            val updated = series.copy(
                seasons = seasons.map { season ->
                    season.copy(
                        episodes = categorized[season.id] ?: existingSeasonsById[season.id]?.episodes.orEmpty()
                    )
                },
                uncategorizedEpisodes = if (items.isEmpty()) {
                    existing?.uncategorizedEpisodes.orEmpty()
                } else {
                    uncategorized
                },
            )
            current + (id to updated)
        }
        episodesState.update { current ->
            current + withExistingDetails(current, categorized.values.flatten() + uncategorized)
        }
    }

    fun clear() {
        moviesState.value = emptyMap()
        seriesState.value = emptyMap()
        episodesState.value = emptyMap()
    }

    // List endpoints return no people or stream info (some no genres either),
    // so keep what a detail screen or a library request already loaded.
    fun upsertMovies(movies: List<Movie>) {
        moviesState.update { current ->
            current + movies.associateBy { it.id }.mapValues { (id, movie) ->
                val existing = current[id] ?: return@mapValues movie
                movie.copy(
                    cast = movie.cast.ifEmpty { existing.cast },
                    crew = movie.crew.ifEmpty { existing.crew },
                    genres = movie.genres.ifEmpty { existing.genres },
                    videoInfo = movie.videoInfo ?: existing.videoInfo,
                )
            }
        }
    }

    fun upsertSeries(series: List<Series>) {
        seriesState.update { current ->
            current + series.associateBy { it.id }.mapValues { (id, newSeries) ->
                val existing = current[id]
                val withDetails = if (existing != null) {
                    newSeries.copy(
                        cast = newSeries.cast.ifEmpty { existing.cast },
                        crew = newSeries.crew.ifEmpty { existing.crew },
                        genres = newSeries.genres.ifEmpty { existing.genres },
                    )
                } else {
                    newSeries
                }
                if (existing != null && existing.seasons.isNotEmpty() && withDetails.seasons.isEmpty()) {
                    withDetails.copy(
                        seasons = existing.seasons,
                        uncategorizedEpisodes = existing.uncategorizedEpisodes,
                    )
                } else {
                    withDetails
                }
            }
        }
    }

    fun upsertEpisodes(episodes: List<Episode>) {
        episodesState.update { current -> current + withExistingDetails(current, episodes) }
    }

    // List endpoints do not return the cast or stream info, so keep what a detail screen already loaded.
    private fun withExistingDetails(current: Map<UUID, Episode>, episodes: List<Episode>): Map<UUID, Episode> =
        episodes.associateBy { it.id }.mapValues { (id, episode) ->
            val existing = current[id] ?: return@mapValues episode
            episode.copy(
                cast = episode.cast.ifEmpty { existing.cast },
                videoInfo = episode.videoInfo ?: existing.videoInfo,
            )
        }

    override suspend fun loadSeasons(seriesId: UUID) = singleFlight.run("LocalMedia:loadSeasons:$seriesId") {
        try {
            // Ensure the series is loaded
            var series = seriesState.value[seriesId]
            if (series == null) {
                loadSeries(seriesId)
                series = seriesState.first()[seriesId] ?: throw RuntimeException("Series not found")
            }

            val existingSeasonsById = series.seasons.associateBy { it.id }
            val updatedSeries = series.copy(
                seasons = jellyfinApiClient.getSeasons(seriesId).mapNotNull { it.toSeason(context) }.map { fresh ->
                    val existing = existingSeasonsById[fresh.id]
                    if (existing != null && existing.episodes.isNotEmpty()) {
                        fresh.copy(episodes = existing.episodes)
                    } else {
                        fresh
                    }
                }
            )
            seriesState.update { it + (updatedSeries.id to updatedSeries) }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.tag(TAG).e(error, "Failed to load seasons for series $seriesId")
            throw error
        }
    }

    override suspend fun loadSeasonEpisodes(seriesId: UUID, seasonId: UUID) =
        singleFlight.run("LocalMedia:loadSeasonEpisodes:$seriesId:$seasonId") {
            try {
                // The "Uncategorized" season is synthetic; its episodes are
                // populated as a side effect of loading real seasons, so
                // selecting that tab must not trigger a Jellyfin API call.
                if (isUncategorizedSeason(seasonId, seriesId)) return@run

                // Ensure the series and season is loaded
                var series = seriesState.value[seriesId]
                if (series == null) {
                    loadSeries(seriesId)
                    series = seriesState.first()[seriesId] ?: throw RuntimeException("Series not found")
                }
                // The season we are about to load episodes for must be present
                // in `series.seasons` for the `seriesState.update { ... }` block
                // below to attach the fetched episodes to it; otherwise the
                // `map { ... }` iterates over an empty list and the freshly
                // fetched episodes are silently dropped, leaving the series
                // detail screen stuck on "Loading seasons…". If the seasons
                // have not been hydrated yet (e.g. `loadSeasons` from
                // `selectSeries` is still racing with us), load them first.
                if (series.seasons.none { it.id == seasonId }) {
                    loadSeasons(seriesId)
                }

                val serverUrl = userSessionRepository.serverUrl.first()
                val seriesName = seriesState.value[seriesId]?.name
                val (categorized, uncategorized) = jellyfinApiClient
                    .getEpisodesInSeason(seriesId, seasonId)
                    .partition { !it.isUncategorizedEpisode() }
                val categorizedEpisodes = categorized.map {
                    it.toEpisode(context, serverUrl, fallbackSeriesId = seriesId, fallbackSeriesName = seriesName)
                }
                val uncategorizedEpisodes = uncategorized.map {
                    it.toEpisode(context, serverUrl, fallbackSeriesId = seriesId, fallbackSeriesName = seriesName)
                }
                seriesState.update { current ->
                    val currentSeries = current[seriesId] ?: return@update current
                    val updatedSeries = currentSeries.copy(
                        seasons = currentSeries.seasons.map {
                            if (it.id == seasonId && it.episodes.isEmpty()) {
                                it.copy(episodes = categorizedEpisodes)
                            } else {
                                it
                            }
                        },
                        uncategorizedEpisodes = (
                            currentSeries.uncategorizedEpisodes + uncategorizedEpisodes
                        ).distinctBy { it.id }
                    )
                    current + (updatedSeries.id to updatedSeries)
                }
                episodesState.update { current ->
                    current + withExistingDetails(current, categorizedEpisodes + uncategorizedEpisodes)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.tag(TAG).e(error, "Failed to load episodes for season $seasonId")
                throw error
            }
        }

    override suspend fun updateWatchProgress(mediaId: UUID, positionMs: Long, durationMs: Long) {
        if (durationMs <= 0) return
        val progressPercent = (positionMs.toDouble() / durationMs.toDouble()) * 100.0
        updateWatchProgressPercent(mediaId, progressPercent)
    }

    override suspend fun updateWatchProgressPercent(mediaId: UUID, progressPercent: Double) {
        if (progressPercent.isNaN()) return
        val normalizedProgressPercent = progressPercent.coerceIn(0.0, 100.0)
        val watched = normalizedProgressPercent >= 90.0

        if (moviesState.value.containsKey(mediaId)) {
            moviesState.update { current ->
                val movie = current[mediaId] ?: return@update current
                current + (mediaId to movie.copy(progress = normalizedProgressPercent, watched = watched))
            }
            return
        }
        if (episodesState.value.containsKey(mediaId)) {
            var updatedEpisode: Episode? = null
            episodesState.update { current ->
                val episode = current[mediaId] ?: return@update current
                val updated = episode.copy(progress = normalizedProgressPercent, watched = watched)
                updatedEpisode = updated
                current + (mediaId to updated)
            }
            updatedEpisode?.let(::updateLoadedSeriesEpisode)
        }
    }

    override suspend fun markAsWatched(mediaId: UUID, watched: Boolean) {
        if (moviesState.value.containsKey(mediaId)) {
            moviesState.update { current ->
                val movie = current[mediaId] ?: return@update current
                current + (mediaId to movie.copy(watched = watched))
            }
            return
        }
        if (episodesState.value.containsKey(mediaId)) {
            var updatedEpisode: Episode? = null
            episodesState.update { current ->
                val episode = current[mediaId] ?: return@update current
                val updated = episode.copy(watched = watched)
                updatedEpisode = updated
                current + (mediaId to updated)
            }
            updatedEpisode?.let(::updateLoadedSeriesEpisode)
        }
    }

    override suspend fun setFavorite(mediaId: UUID, favorite: Boolean) {
        if (moviesState.value.containsKey(mediaId)) {
            moviesState.update { current ->
                val movie = current[mediaId] ?: return@update current
                current + (mediaId to movie.copy(favorite = favorite))
            }
            return
        }
        if (seriesState.value.containsKey(mediaId)) {
            seriesState.update { current ->
                val series = current[mediaId] ?: return@update current
                current + (mediaId to series.copy(favorite = favorite))
            }
            return
        }
        if (episodesState.value.containsKey(mediaId)) {
            var updatedEpisode: Episode? = null
            episodesState.update { current ->
                val episode = current[mediaId] ?: return@update current
                val updated = episode.copy(favorite = favorite)
                updatedEpisode = updated
                current + (mediaId to updated)
            }
            updatedEpisode?.let(::updateLoadedSeriesEpisode)
        }
    }

    override suspend fun updatePlaybackPosition(
        mediaId: UUID,
        playbackPositionTicks: Long,
        runtimeTicks: Long,
    ) {
        // Server-side operation — not persisted locally
    }

    private fun updateLoadedSeriesEpisode(updatedEpisode: Episode) {
        seriesState.update { current ->
            val series = current[updatedEpisode.seriesId] ?: return@update current
            var changed = false
            val seasons = series.seasons.map { season ->
                if (season.episodes.none { it.id == updatedEpisode.id }) {
                    season
                } else {
                    changed = true
                    season.copy(
                        episodes = season.episodes.map { episode ->
                            if (episode.id == updatedEpisode.id) updatedEpisode else episode
                        }
                    )
                }
            }
            val uncategorizedEpisodes = if (
                series.uncategorizedEpisodes.none { it.id == updatedEpisode.id }
            ) {
                series.uncategorizedEpisodes
            } else {
                changed = true
                series.uncategorizedEpisodes.map { episode ->
                    if (episode.id == updatedEpisode.id) updatedEpisode else episode
                }
            }
            if (changed) {
                current + (series.id to series.copy(
                    seasons = seasons,
                    uncategorizedEpisodes = uncategorizedEpisodes,
                ))
            } else {
                current
            }
        }
    }

    private companion object {
        const val TAG = "InMemoryMediaRepository"
    }
}
