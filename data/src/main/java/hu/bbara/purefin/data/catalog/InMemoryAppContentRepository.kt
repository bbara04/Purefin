package hu.bbara.purefin.data.catalog

import android.content.Context
import androidx.datastore.core.DataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.concurrency.SingleFlight
import hu.bbara.purefin.core.data.HomeLoadState
import hu.bbara.purefin.core.data.HomeRepository
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.data.converter.toEpisode
import hu.bbara.purefin.data.converter.toLibrary
import hu.bbara.purefin.data.converter.toMovie
import hu.bbara.purefin.data.converter.toSeason
import hu.bbara.purefin.data.converter.toSeries
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import hu.bbara.purefin.data.offline.cache.HomeCache
import hu.bbara.purefin.data.offline.cache.HomeCacheSerializer
import hu.bbara.purefin.data.offline.cache.toCachedEpisode
import hu.bbara.purefin.data.offline.cache.toCachedItem
import hu.bbara.purefin.data.offline.cache.toCachedLibrary
import hu.bbara.purefin.data.offline.cache.toCachedMovie
import hu.bbara.purefin.data.offline.cache.toCachedSeries
import hu.bbara.purefin.data.offline.cache.toEpisode
import hu.bbara.purefin.data.offline.cache.toLibrary
import hu.bbara.purefin.data.offline.cache.toMedia
import hu.bbara.purefin.data.offline.cache.toMovie
import hu.bbara.purefin.data.offline.cache.toSeries
import hu.bbara.purefin.model.Library
import hu.bbara.purefin.model.LibraryKind
import hu.bbara.purefin.model.Media
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import timber.log.Timber

@Singleton
class InMemoryAppContentRepository @Inject constructor(
    val userSessionRepository: UserSessionRepository,
    val jellyfinApiClient: JellyfinApiClient,
    private val homeCacheDataStore: DataStore<HomeCache>,
    private val onlineMediaRepository: InMemoryLocalMediaRepository,
    private val networkMonitor: NetworkMonitor,
    private val singleFlight: SingleFlight,
    @ApplicationContext private val context: Context,
) : HomeRepository {
    private val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineExceptionHandler { _, error ->
            Timber.tag(TAG).w(error, "Home repository background task failed")
        }
    )
    private var cacheLoadJob: Job? = null
    private var refreshJob: Job? = null

    @OptIn(ExperimentalAtomicApi::class)
    private val initialized = AtomicBoolean(false)

    private val librariesState = MutableStateFlow<List<Library>>(emptyList())
    override val libraries: StateFlow<List<Library>> = librariesState.asStateFlow()

    private val suggestionsState = MutableStateFlow<List<Media>>(emptyList())
    override val suggestions: StateFlow<List<Media>> = suggestionsState.asStateFlow()

    private val continueWatchingState = MutableStateFlow<List<Media>>(emptyList())
    override val continueWatching: StateFlow<List<Media>> = continueWatchingState.asStateFlow()

    private val nextUpState = MutableStateFlow<List<Media>>(emptyList())
    override val nextUp: StateFlow<List<Media>> = nextUpState.asStateFlow()

    private val latestLibraryContentState = MutableStateFlow<Map<UUID, List<Media>>>(emptyMap())
    override val latestLibraryContent: StateFlow<Map<UUID, List<Media>>> = latestLibraryContentState.asStateFlow()

    private val loadStateState = MutableStateFlow(HomeLoadState.LOADING)
    override val loadState: StateFlow<HomeLoadState> = loadStateState.asStateFlow()

    init {
        ensureReady()
    }

    @OptIn(ExperimentalAtomicApi::class)
    override fun ensureReady() {
        if (!initialized.compareAndSet(expectedValue = false, newValue = true)) {
            return
        }
        Timber.tag(TAG).d("Initializing home repository")
        val loadJob = scope.launch { loadHomeCache() }
        cacheLoadJob = loadJob
        scope.launch {
            loadJob.join()
            refreshHomeData()
        }
    }

    override suspend fun refreshHomeData() {
        cacheLoadJob?.join()
        val job = synchronized(this) {
            refreshJob?.takeIf { it.isActive } ?: scope.launch {
                val snapshot = snapshotHomeContent()
                try {
                    Timber.tag(TAG).d("Refreshing home data")
                    if (!networkMonitor.isOnline.first()) {
                        loadStateState.value = HomeLoadState.FAILED
                        return@launch
                    }
                    loadLibraries()
                    loadSuggestions()
                    loadContinueWatching()
                    loadNextUp()
                    loadLatestLibraryContent()
                    Timber.tag(TAG).d("Home refresh successful")
                    loadStateState.value = HomeLoadState.LOADED
                    persistHomeCache()
                } catch (error: CancellationException) {
                    throw error
                } catch (error: HomeRefreshFailedException) {
                    restoreHomeContent(snapshot)
                    loadStateState.value = HomeLoadState.FAILED
                    Timber.tag(TAG).w(error.cause, "Home refresh failed; keeping cached content")
                } catch (error: Exception) {
                    restoreHomeContent(snapshot)
                    loadStateState.value = HomeLoadState.FAILED
                    Timber.tag(TAG).w(error, "Home refresh failed; keeping cached content")
                    networkMonitor.checkConnection()
                }
            }.also { refreshJob = it }
        }
        job.join()
    }

    /**
     * Cancels any in-flight refresh and drops the in-memory home content and the persisted home cache.
     */
    suspend fun clear() {
        cacheLoadJob?.cancelAndJoin()
        val runningRefresh = synchronized(this) { refreshJob }
        runningRefresh?.cancelAndJoin()
        librariesState.value = emptyList()
        suggestionsState.value = emptyList()
        continueWatchingState.value = emptyList()
        nextUpState.value = emptyList()
        latestLibraryContentState.value = emptyMap()
        loadStateState.value = HomeLoadState.LOADING
        homeCacheDataStore.updateData { HomeCacheSerializer.defaultValue }
    }

    // The only writers of the two rows, so that they stay de-duplicated: one Continue Watching
    // entry per series, and no Next Up entry for a series that is already in Continue Watching.
    private fun publishContinueWatching(media: List<Media>) {
        continueWatchingState.value = media.distinctBy { (it as? Media.EpisodeMedia)?.seriesId ?: it }
    }

    private fun publishNextUp(media: List<Media>) {
        val continuedSeriesIds = continueWatchingState.value
            .filterIsInstance<Media.EpisodeMedia>()
            .map { it.seriesId }
            .toSet()
        nextUpState.value = media.filterNot { it is Media.EpisodeMedia && it.seriesId in continuedSeriesIds }
    }

    private suspend fun loadHomeCache() {
        Timber.tag(TAG).d("Loading home cache")
        val cache = homeCacheDataStore.data.first()
        if (cache.libraries.isNotEmpty()) {
            val libraries = cache.libraries.mapNotNull { it.toLibrary() }
            librariesState.value = libraries
            onlineMediaRepository.upsertMovies(
                libraries.filter { it.type == LibraryKind.MOVIES }.flatMap { it.movies.orEmpty() }
            )
            onlineMediaRepository.upsertSeries(
                libraries.filter { it.type == LibraryKind.SERIES }.flatMap { it.series.orEmpty() }
            )
        }
        if (cache.suggestions.isNotEmpty()) {
            suggestionsState.value = cache.suggestions.mapNotNull { it.toMedia() }
        }
        if (cache.continueWatching.isNotEmpty()) {
            publishContinueWatching(cache.continueWatching.mapNotNull { it.toMedia() })
        }
        if (cache.nextUp.isNotEmpty()) {
            publishNextUp(cache.nextUp.mapNotNull { it.toMedia() })
        }
        if (cache.latestLibraryContent.isNotEmpty()) {
            latestLibraryContentState.value = cache.latestLibraryContent.mapNotNull { (key, items) ->
                val uuid = runCatching { UUID.fromString(key) }.getOrNull() ?: return@mapNotNull null
                uuid to items.mapNotNull { it.toMedia() }
            }.toMap()
        }
        if (cache.movies.isNotEmpty()) {
            onlineMediaRepository.upsertMovies(cache.movies.mapNotNull { it.toMovie() })
        }
        if (cache.series.isNotEmpty()) {
            onlineMediaRepository.upsertSeries(cache.series.mapNotNull { it.toSeries() })
        }
        if (cache.episodes.isNotEmpty()) {
            onlineMediaRepository.upsertEpisodes(cache.episodes.mapNotNull { it.toEpisode() })
        }
        Timber.tag(TAG).d("Home cache loaded")
    }

    private suspend fun persistHomeCache() {
        val referencedMediaIds = collectReferencedMediaIds()
        val movies = onlineMediaRepository.movies.value
        val series = onlineMediaRepository.series.value
        val episodes = onlineMediaRepository.episodes.value
        val cache = HomeCache(
            suggestions = suggestionsState.value.map { it.toCachedItem() },
            continueWatching = continueWatchingState.value.map { it.toCachedItem() },
            nextUp = nextUpState.value.map { it.toCachedItem() },
            latestLibraryContent = latestLibraryContentState.value.map { (uuid, items) ->
                uuid.toString() to items.map { it.toCachedItem() }
            }.toMap(),
            libraries = librariesState.value.map { it.toCachedLibrary() },
            movies = referencedMediaIds.movieIds.mapNotNull { movies[it] }.map { it.toCachedMovie() },
            series = referencedMediaIds.seriesIds.mapNotNull { series[it] }.map { it.toCachedSeries() },
            episodes = referencedMediaIds.episodeIds.mapNotNull { episodes[it] }.map { it.toCachedEpisode() },
        )
        homeCacheDataStore.updateData { cache }
    }

    private fun collectReferencedMediaIds(): ReferencedHomeMediaIds {
        val movieIds = mutableSetOf<UUID>()
        val seriesIds = mutableSetOf<UUID>()
        val episodeIds = mutableSetOf<UUID>()
        val referencedMedia = buildList {
            addAll(suggestionsState.value)
            addAll(continueWatchingState.value)
            addAll(nextUpState.value)
            latestLibraryContentState.value.values.forEach { addAll(it) }
        }

        referencedMedia.forEach { media ->
            when (media) {
                is Media.MovieMedia -> movieIds += media.movieId
                is Media.SeriesMedia -> seriesIds += media.seriesId
                is Media.SeasonMedia -> seriesIds += media.seriesId
                is Media.EpisodeMedia -> episodeIds += media.episodeId
            }
        }

        return ReferencedHomeMediaIds(
            movieIds = movieIds,
            seriesIds = seriesIds,
            episodeIds = episodeIds,
        )
    }

    private suspend fun loadLibraries() = singleFlight.run("AppContent:loadLibraries") {
        val librariesItem = runCatching { jellyfinApiClient.getLibraries() }
            .getOrElse { error ->
                handleRefreshFailure(error, "Unable to load libraries")
            }
        val filteredLibraries = librariesItem.filter {
            it.collectionType == CollectionType.MOVIES || it.collectionType == CollectionType.TVSHOWS
        }
        val emptyLibraries = filteredLibraries.mapNotNull { it.toLibrary(context, serverUrl()) }
        librariesState.value = emptyLibraries

        val filledLibraries = emptyLibraries.map { loadLibrary(it) }
        librariesState.value = filledLibraries

        val movies = filledLibraries.filter { it.type == LibraryKind.MOVIES }.flatMap { it.movies.orEmpty() }
        onlineMediaRepository.upsertMovies(movies)

        val series = filledLibraries.filter { it.type == LibraryKind.SERIES }.flatMap { it.series.orEmpty() }
        onlineMediaRepository.upsertSeries(series)
    }

    private suspend fun loadLibrary(library: Library): Library {
        val contentItem = runCatching { jellyfinApiClient.getLibraryContent(library.id) }
            .getOrElse { error ->
                handleRefreshFailure(error, "Unable to load library ${library.id}")
            }
        return when (library.type) {
            LibraryKind.MOVIES -> library.copy(
                movies = contentItem.mapNotNull { it.toMovie(context, serverUrl()) },
                size = contentItem.size,
            )
            LibraryKind.SERIES -> library.copy(
                series = contentItem.mapNotNull { it.toSeries(context, serverUrl()) },
                size = contentItem.size,
            )
        }
    }

    private suspend fun loadSuggestions() = singleFlight.run("AppContent:loadSuggestions") {
        val suggestionsItems = runCatching { jellyfinApiClient.getSuggestions() }
            .getOrElse { error ->
                handleRefreshFailure(error, "Unable to load suggestions")
            }
        // Upsert full episode details BEFORE publishing the new row, so the
        // home viewmodel's `combine` of this flow with the local media
        // repository never observes an empty intermediate state. If we
        // assigned suggestionsState first, the new episode IDs would be
        // unresolvable for a single emission and the Suggestions section
        // would briefly drop from the home screen.
        suggestionsItems.forEach { item ->
            if (item.type == BaseItemKind.EPISODE) {
                onlineMediaRepository.upsertEpisodes(listOf(item.toEpisode(context, serverUrl())))
            }
        }
        suggestionsState.value = suggestionsItems.mapNotNull { item ->
            when (item.type) {
                BaseItemKind.MOVIE -> Media.MovieMedia(movieId = item.id)
                BaseItemKind.EPISODE -> item.seriesId?.let { seriesId ->
                    Media.EpisodeMedia(episodeId = item.id, seriesId = seriesId)
                }
                else -> {
                    Timber.tag(TAG).w("Skipping item with unsupported type ${item.type}: ${item.id}")
                    null
                }
            }
        }
    }

    private suspend fun loadContinueWatching() = singleFlight.run("AppContent:loadContinueWatching") {
        val continueWatchingItems = runCatching { jellyfinApiClient.getContinueWatching() }
            .getOrElse { error ->
                handleRefreshFailure(error, "Unable to load continue watching")
            }
        // Upsert full episode details BEFORE publishing the new row, so the
        // home viewmodel's `combine` of this flow with the local media
        // repository never observes an empty intermediate state. If we
        // assigned continueWatchingState first, the new episode IDs would
        // be unresolvable for a single emission and the Continue Watching
        // section would briefly drop from the home screen.
        continueWatchingItems.forEach { item ->
            if (item.type == BaseItemKind.EPISODE) {
                onlineMediaRepository.upsertEpisodes(listOf(item.toEpisode(context, serverUrl())))
            }
        }
        val media = continueWatchingItems.mapNotNull { item ->
            when (item.type) {
                BaseItemKind.MOVIE -> Media.MovieMedia(movieId = item.id)
                BaseItemKind.EPISODE -> item.seriesId?.let { seriesId ->
                    Media.EpisodeMedia(episodeId = item.id, seriesId = seriesId)
                }
                else -> {
                    Timber.tag(TAG).w("Skipping item with unsupported type ${item.type}: ${item.id}")
                    null
                }
            }
        }
        publishContinueWatching(media)
    }

    private suspend fun loadNextUp() = singleFlight.run("AppContent:loadNextUp") {
        val nextUpItems = runCatching { jellyfinApiClient.getNextUpEpisodes() }
            .getOrElse { error ->
                handleRefreshFailure(error, "Unable to load next up")
            }
        // Upsert full episode details BEFORE publishing the new row, so the
        // home viewmodel's `combine` of this flow with the local media
        // repository never observes an empty intermediate state. If we
        // assigned nextUpState first, the new episode IDs would be
        // unresolvable for a single emission and the Next Up section
        // would briefly drop from the home screen.
        nextUpItems.forEach { item ->
            onlineMediaRepository.upsertEpisodes(listOf(item.toEpisode(context, serverUrl())))
        }
        val media = nextUpItems.mapNotNull { item ->
            item.seriesId?.let { seriesId ->
                Media.EpisodeMedia(episodeId = item.id, seriesId = seriesId)
            }
        }
        publishNextUp(media)
    }

    private suspend fun loadLatestLibraryContent() = singleFlight.run("AppContent:loadLatestLibraryContent") {
        // Reuse the libraries already loaded by loadLibraries() so we don't refetch
        // the same /Users/{userId}/Views response a second time per refresh.
        val filteredLibraries = librariesState.value
        val url = serverUrl()
        val latestLibraryContents = filteredLibraries.associate { library ->
            val latestFromLibrary = runCatching { jellyfinApiClient.getLatestFromLibrary(library.id) }
                .getOrElse { error ->
                    handleRefreshFailure(error, "Unable to load latest items for library ${library.id}")
                }
            library.id to when (library.type) {
                LibraryKind.MOVIES -> latestFromLibrary.mapNotNull {
                    val movie = it.toMovie(context, url) ?: return@mapNotNull null
                    Media.MovieMedia(movieId = movie.id)
                }
                LibraryKind.SERIES -> latestFromLibrary.mapNotNull {
                    when (it.type) {
                        BaseItemKind.SERIES -> {
                            val series = it.toSeries(context, url) ?: return@mapNotNull null
                            Media.SeriesMedia(seriesId = series.id)
                        }
                        BaseItemKind.SEASON -> {
                            val season = it.toSeason(context) ?: return@mapNotNull null
                            Media.SeasonMedia(seasonId = season.id, seriesId = season.seriesId)
                        }
                        BaseItemKind.EPISODE -> {
                            val episode = it.toEpisode(context, url)
                            Media.EpisodeMedia(episodeId = episode.id, seriesId = episode.seriesId)
                        }
                        else -> {
                            Timber.tag(TAG).w("Skipping item with unsupported type ${it.type}: ${it.id}")
                            null
                        }
                    }
                }
            }
        }
        latestLibraryContentState.value = latestLibraryContents
    }

    private suspend fun serverUrl(): String {
        return userSessionRepository.serverUrl.first()
    }

    private fun snapshotHomeContent(): HomeContentSnapshot = HomeContentSnapshot(
        libraries = librariesState.value,
        suggestions = suggestionsState.value,
        continueWatching = continueWatchingState.value,
        nextUp = nextUpState.value,
        latestLibraryContent = latestLibraryContentState.value,
    )

    private fun restoreHomeContent(snapshot: HomeContentSnapshot) {
        librariesState.value = snapshot.libraries
        suggestionsState.value = snapshot.suggestions
        continueWatchingState.value = snapshot.continueWatching
        nextUpState.value = snapshot.nextUp
        latestLibraryContentState.value = snapshot.latestLibraryContent
    }

    private suspend fun handleRefreshFailure(error: Throwable, message: String): Nothing {
        if (error is CancellationException) {
            throw error
        }
        Timber.tag(TAG).w(error, message)
        networkMonitor.checkConnection()
        throw HomeRefreshFailedException(error)
    }

    companion object {
        private const val TAG = "InMemoryAppContentRepo"
    }
}

private data class ReferencedHomeMediaIds(
    val movieIds: Set<UUID>,
    val seriesIds: Set<UUID>,
    val episodeIds: Set<UUID>,
)

private data class HomeContentSnapshot(
    val libraries: List<Library>,
    val suggestions: List<Media>,
    val continueWatching: List<Media>,
    val nextUp: List<Media>,
    val latestLibraryContent: Map<UUID, List<Media>>,
)

private class HomeRefreshFailedException(cause: Throwable) : RuntimeException(cause)
