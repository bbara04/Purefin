package hu.bbara.purefin.core.feature.content.movie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.Offline
import hu.bbara.purefin.core.data.LocalMediaRepository
import hu.bbara.purefin.core.download.DownloadState
import hu.bbara.purefin.core.download.MediaDownloadController
import hu.bbara.purefin.core.data.MediaMetadataUpdater
import hu.bbara.purefin.core.data.AudioTrackChoice
import hu.bbara.purefin.core.data.MediaTrackChoices
import hu.bbara.purefin.core.data.MediaTrackChoicesRepository
import hu.bbara.purefin.core.data.MediaTrackSelection
import hu.bbara.purefin.core.data.SubtitleTrackChoice
import hu.bbara.purefin.core.data.resolveSelection
import hu.bbara.purefin.core.navigation.MovieDto
import hu.bbara.purefin.core.navigation.NavigationManager
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.core.player.preference.TrackPreferencesRepository
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.model.SubtitleTrackProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class MovieScreenViewModel @Inject constructor(
    private val defaultMediaCatalogReader: LocalMediaRepository,
    @param:Offline private val offlineMediaCatalogReader: LocalMediaRepository,
    private val navigationManager: NavigationManager,
    private val mediaDownloadManager: MediaDownloadController,
    private val mediaMetadataUpdater: MediaMetadataUpdater,
    private val mediaTrackChoicesRepository: MediaTrackChoicesRepository,
    private val trackPreferencesRepository: TrackPreferencesRepository,
): ViewModel() {

    private val _movie = MutableStateFlow<MovieDto?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val movie: StateFlow<Movie?> = _movie
        .flatMapLatest { movie ->
            if (movie == null) {
                flowOf(null)
            } else {
                mediaCatalogReader(movie.offline).getMovie(movie.id)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    private val _refreshFailed = MutableStateFlow(false)
    val refreshFailed: StateFlow<Boolean> = _refreshFailed.asStateFlow()

    private val _downloadState = MutableStateFlow<DownloadState>(DownloadState.NotDownloaded)
    val downloadState: StateFlow<DownloadState> = _downloadState.asStateFlow()

    /** Audio and subtitle tracks of the movie, or null when they cannot be loaded (e.g. offline). */
    @OptIn(ExperimentalCoroutinesApi::class)
    val trackChoices: StateFlow<MediaTrackChoices?> = _movie
        .flatMapLatest { movie ->
            flow {
                emit(null)
                if (movie != null && !movie.offline) {
                    emit(mediaTrackChoicesRepository.getTrackChoices(movie.id))
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val trackSelection: StateFlow<MediaTrackSelection> = combine(
        trackChoices,
        _movie.flatMapLatest { movie ->
            if (movie == null) {
                flowOf(null)
            } else {
                trackPreferencesRepository.getMediaPreferences(movie.id.toString())
            }
        }
    ) { choices, preferences ->
        if (choices == null || preferences == null) {
            MediaTrackSelection()
        } else {
            choices.resolveSelection(preferences)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MediaTrackSelection())

    fun onBack() {
        navigationManager.pop()
    }

    fun onPlay() {
        val id = movie.value?.id?.toString() ?: return
        navigationManager.navigate(Route.PlayerRoute(mediaId = id))
    }

    fun onPlayFromBeginning() {
        val id = movie.value?.id?.toString() ?: return
        navigationManager.navigate(Route.PlayerRoute(mediaId = id, startFromBeginning = true))
    }

    fun onGoHome() {
        navigationManager.replaceAll(Route.Home)
    }

    fun selectMovie(movie: MovieDto) {
        _movie.value = movie
        loadMovie(movie)
        viewModelScope.launch {
            mediaDownloadManager.observeDownloadState(movie.id.toString()).collect {
                _downloadState.value = it
            }
        }
    }

    fun retry() {
        val movie = _movie.value ?: return
        loadMovie(movie)
    }

    private fun loadMovie(movie: MovieDto) {
        _loadFailed.value = false
        viewModelScope.launch {
            try {
                mediaCatalogReader(movie.offline).loadMovie(movie.id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _loadFailed.value = true
            }
        }
    }

    fun refresh() {
        val movie = _movie.value ?: return
        viewModelScope.launch {
            try {
                mediaCatalogReader(movie.offline).refreshMovie(movie.id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                Timber.w(error, "Failed to refresh ${movie.id}")
                _refreshFailed.value = true
            }
        }
    }

    fun onRefreshFailureShown() {
        _refreshFailed.value = false
    }

    fun markAsWatched(watched: Boolean) {
        val movieId = movie.value?.id ?: return
        viewModelScope.launch {
            mediaMetadataUpdater.markAsWatched(movieId, watched)
        }
    }

    fun setFavorite(favorite: Boolean) {
        val mediaId = movie.value?.id ?: return
        viewModelScope.launch {
            try {
                mediaMetadataUpdater.setFavorite(mediaId, favorite)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.w(e, "Failed to set favorite=$favorite for $mediaId")
            }
        }
    }

    fun onDownloadClick() {
        val movieId = movie.value?.id ?: return
        viewModelScope.launch {
            when (_downloadState.value) {
                is DownloadState.NotDownloaded, is DownloadState.Failed -> {
                    mediaDownloadManager.downloadMovie(movieId)
                }
                is DownloadState.Downloading -> {
                    mediaDownloadManager.cancelDownload(movieId)
                }
                is DownloadState.Downloaded -> {
                    mediaDownloadManager.cancelDownload(movieId)
                    if (_movie.value?.offline == true) {
                        navigationManager.pop()
                    }
                }
            }
        }
    }

    fun selectAudio(choice: AudioTrackChoice) {
        val movieId = _movie.value?.id ?: return
        viewModelScope.launch {
            trackPreferencesRepository.saveAudioPreference(movieId.toString(), choice.properties)
        }
    }

    /** Selects [choice], or turns subtitles off when it is null. */
    fun selectSubtitle(choice: SubtitleTrackChoice?) {
        val movieId = _movie.value?.id ?: return
        viewModelScope.launch {
            trackPreferencesRepository.saveSubtitlePreference(
                movieId.toString(),
                choice?.properties ?: SubtitleTrackProperties(isOff = true)
            )
        }
    }

    private fun mediaCatalogReader(offline: Boolean): LocalMediaRepository {
        return if (offline) offlineMediaCatalogReader else defaultMediaCatalogReader
    }
}
