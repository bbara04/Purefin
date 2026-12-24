package hu.bbara.purefin.core.feature.browse.home

import hu.bbara.purefin.core.data.NextEpisodeResolver
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.data.HomeRepository
import hu.bbara.purefin.core.data.LocalMediaRepository
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.core.feature.browse.home.refresh.HomeRefreshCoordinator
import hu.bbara.purefin.core.feature.logout.LogoutUseCase
import hu.bbara.purefin.core.data.MediaMetadataUpdater
import hu.bbara.purefin.core.settings.SettingsRepository
import hu.bbara.purefin.core.settings.sortByHomeLibraryOrder
import hu.bbara.purefin.core.model.EpisodeUiModel
import hu.bbara.purefin.core.model.LibraryUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.core.model.MovieUiModel
import hu.bbara.purefin.core.model.SeriesUiModel
import hu.bbara.purefin.core.navigation.EpisodeDto
import hu.bbara.purefin.core.navigation.LibraryDto
import hu.bbara.purefin.core.navigation.MovieDto
import hu.bbara.purefin.core.navigation.NavigationManager
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.core.navigation.SeriesDto
import hu.bbara.purefin.model.LibraryKind
import hu.bbara.purefin.model.Media
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class AppViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    private val localMediaRepository: LocalMediaRepository,
    private val userSessionRepository: UserSessionRepository,
    private val mediaMetadataUpdater: MediaMetadataUpdater,
    private val navigationManager: NavigationManager,
    private val homeRefreshCoordinator: HomeRefreshCoordinator,
    private val settingsRepository: SettingsRepository,
    private val networkMonitor: NetworkMonitor,
    private val nextEpisodeResolver: NextEpisodeResolver,
    private val logoutUseCase: LogoutUseCase,
    @param:ApplicationContext private val context: Context,
) : ViewModel() {

    private val _isRefreshing = MutableStateFlow(false)
    val loadState = homeRepository.loadState

    /** The id the player can start for [media]; a series resolves to its next episode. */
    suspend fun resolvePlayableId(media: MediaUiModel): UUID? = when (media) {
        is SeriesUiModel -> runCatching { nextEpisodeResolver.resolve(media.id)?.id }.getOrNull()
        else -> media.id
    }

    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    private val _isCheckingConnection = MutableStateFlow(false)
    val isCheckingConnection: StateFlow<Boolean> = _isCheckingConnection.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnline
        .stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            true
        )

    val serverUrl: StateFlow<String> = userSessionRepository.serverUrl
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5_000),
            ""
        )

    val libraries = homeRepository.libraries.map { libraries ->
        libraries.map {
            LibraryUiModel(
                id = it.id,
                name = it.name,
                type = it.type,
                posterUrl = it.posterUrl,
                size = it.size,
                isEmpty = when (it.type) {
                    LibraryKind.MOVIES -> localMediaRepository.movies.value.isEmpty()
                    LibraryKind.SERIES -> localMediaRepository.series.value.isEmpty()
                }
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** [libraries] in the order the user arranged the home screen. */
    val homeLibraries = combine(libraries, settingsRepository.settings) { libraries, settings ->
        settings.sortByHomeLibraryOrder(libraries) { it.id.toString() }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val suggestions = combine(
        homeRepository.suggestions,
        localMediaRepository.movies,
        localMediaRepository.series,
        localMediaRepository.episodes
    ) { list, moviesMap, seriesMap, episodesMap ->
        list.mapNotNull { media ->
            when (media) {
                is Media.MovieMedia -> moviesMap[media.movieId]?.let {
                    MovieUiModel(movie = it)
                }
                is Media.SeriesMedia -> seriesMap[media.seriesId]?.let {
                    SeriesUiModel(series = it, resources = context.resources)
                }
                is Media.EpisodeMedia -> episodesMap[media.episodeId]?.let {
                    EpisodeUiModel(episode = it)
                }
                else -> null
            }
        }.distinctBy { it.id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val continueWatching = combine(
        homeRepository.continueWatching,
        localMediaRepository.movies,
        localMediaRepository.episodes
    ) { list, moviesMap, episodesMap ->
        list.mapNotNull { media ->
            when (media) {
                is Media.MovieMedia -> moviesMap[media.movieId]?.let {
                    MovieUiModel(movie = it)
                }
                is Media.EpisodeMedia -> episodesMap[media.episodeId]?.let {
                    EpisodeUiModel(episode = it)
                }
                else -> null
            }
        }.distinctBy { it.id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val nextUp = combine(
        homeRepository.nextUp,
        localMediaRepository.episodes
    ) { list, episodesMap ->
        list.mapNotNull { media ->
            when (media) {
                is Media.EpisodeMedia -> episodesMap[media.episodeId]?.let {
                    EpisodeUiModel(episode = it)
                }
                else -> null
            }
        }.distinctBy { it.id }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    val latestLibraryContent = combine(
        homeRepository.latestLibraryContent,
        localMediaRepository.movies,
        localMediaRepository.series,
        localMediaRepository.episodes,
        settingsRepository.settings,
    ) { libraryMap, moviesMap, seriesMap, episodesMap, settings ->
        libraryMap
            .filter { (libraryId, _) ->
                settings.booleanSettings["home_library_visible_$libraryId"] ?: true
            }
            .mapValues { (_, items) ->
                items.mapNotNull { media ->
                    when (media) {
                        is Media.MovieMedia -> moviesMap[media.movieId]?.let {
                            MovieUiModel(movie = it)
                        }
                        is Media.EpisodeMedia -> episodesMap[media.episodeId]?.let {
                            EpisodeUiModel(episode = it)
                        }
                        is Media.SeriesMedia -> seriesMap[media.seriesId]?.let {
                            SeriesUiModel(series = it, resources = context.resources)
                        }
                        is Media.SeasonMedia -> seriesMap[media.seriesId]?.let {
                            SeriesUiModel(series = it, resources = context.resources)
                        }
                    }
                }.distinctBy { it.id }
            }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyMap()
    )

    fun markAsWatched(mediaUiModel: MediaUiModel, watched: Boolean) {
        viewModelScope.launch {
            try {
                mediaMetadataUpdater.markAsWatched(mediaUiModel.id, watched)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to mark ${mediaUiModel.id} as watched=$watched")
            }
        }
    }

    fun onLibrarySelected(id: UUID, name: String) {
        viewModelScope.launch {
            navigationManager.navigate(
                Route.LibraryRoute(library = LibraryDto(
                    id = id,
                    name = name
                )
                ))
        }
    }

    fun onMediaSelected(mediaUiModel : MediaUiModel) {
        when (mediaUiModel) {
            is MovieUiModel -> onMovieSelected(mediaUiModel.id)
            is SeriesUiModel -> onSeriesSelected(mediaUiModel.id)
            is EpisodeUiModel -> onEpisodeSelected(
                seriesId = mediaUiModel.seriesId,
                seasonId = mediaUiModel.seasonId,
                episodeId = mediaUiModel.id
            )
        }
    }

    private fun onMovieSelected(movieId: UUID) {
        navigationManager.navigate(
            Route.MovieRoute(
                MovieDto(
                    id = movieId,
                )
        ))
    }

    private fun onSeriesSelected(seriesId: UUID) {
        viewModelScope.launch {
            navigationManager.navigate(
                Route.SeriesRoute(
                    SeriesDto(
                        id = seriesId,
                    )
            ))
        }
    }

    private fun onEpisodeSelected(seriesId: UUID, seasonId: UUID, episodeId: UUID) {
        viewModelScope.launch {
            navigationManager.navigate(
                Route.EpisodeRoute(
                    EpisodeDto(
                        id = episodeId,
                        seasonId = seasonId,
                        seriesId = seriesId
                    )
            ))
        }
    }

    fun onBack() {
        navigationManager.pop()
    }


    fun onGoHome() {
        navigationManager.replaceAll(Route.Home)
    }

    fun onResumed() {
        viewModelScope.launch {
            networkMonitor.checkConnection()
            homeRefreshCoordinator.onResumed()
        }
    }

    fun onRefresh() {
        viewModelScope.launch {
            networkMonitor.checkConnection()
            homeRefreshCoordinator.onRefresh { isRefreshing ->
                _isRefreshing.value = isRefreshing
            }
        }
    }

    fun checkConnection() {
        viewModelScope.launch {
            if (_isCheckingConnection.value) return@launch
            _isCheckingConnection.value = true
            val isConnected = networkMonitor.checkConnection()
            _isCheckingConnection.value = false
            if (isConnected) {
                homeRefreshCoordinator.onRefresh { isRefreshing ->
                    _isRefreshing.value = isRefreshing
                }
            }
        }
    }

    fun openSearch() {
        navigationManager.navigate(Route.HomeSearchRoute)
    }

    fun openSettings() {
        navigationManager.navigate(Route.SettingsRoute)
    }

    fun logout() {
        viewModelScope.launch {
            logoutUseCase()
        }
    }
}
