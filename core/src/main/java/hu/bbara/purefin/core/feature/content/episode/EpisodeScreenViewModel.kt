package hu.bbara.purefin.core.feature.content.episode

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.Offline
import hu.bbara.purefin.core.data.LocalMediaRepository
import hu.bbara.purefin.core.download.DownloadState
import hu.bbara.purefin.core.download.MediaDownloadController
import hu.bbara.purefin.core.data.MediaMetadataUpdater
import hu.bbara.purefin.core.navigation.EpisodeDto
import hu.bbara.purefin.core.navigation.NavigationManager
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.core.navigation.SeriesDto
import hu.bbara.purefin.model.Episode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import timber.log.Timber
import javax.inject.Inject

@HiltViewModel
class EpisodeScreenViewModel @Inject constructor(
    private val defaultMediaCatalogReader: LocalMediaRepository,
    @param:Offline private val offlineMediaCatalogReader: LocalMediaRepository,
    private val navigationManager: NavigationManager,
    private val mediaDownloadManager: MediaDownloadController,
    private val mediaMetadataUpdater: MediaMetadataUpdater,
): ViewModel() {

    private val _episode = MutableStateFlow<EpisodeDto?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val episode: StateFlow<Episode?> = _episode
        .flatMapLatest { episode ->
            if (episode == null) {
                flowOf(null)
            } else {
                mediaCatalogReader(episode.offline).getEpisode(episode.id)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _loadFailed = MutableStateFlow(false)
    val loadFailed: StateFlow<Boolean> = _loadFailed.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val downloadState: StateFlow<DownloadState> = _episode
        .flatMapLatest { episode ->
            if (episode == null) {
                flowOf(DownloadState.NotDownloaded)
            } else {
                mediaDownloadManager.observeDownloadState(episode.id.toString())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DownloadState.NotDownloaded)

    fun onBack() {
        navigationManager.pop()
    }

    fun onSeriesClick() {
        val episode = _episode.value ?: return
        navigationManager.navigate(
            Route.SeriesRoute(
                SeriesDto(id = episode.seriesId, offline = episode.offline)
            )
        )
    }

    fun selectEpisode(episode: EpisodeDto) {
        _episode.value = episode
        loadEpisode(episode)
    }

    fun retry() {
        val episode = _episode.value ?: return
        loadEpisode(episode)
    }

    private fun loadEpisode(episode: EpisodeDto) {
        _loadFailed.value = false
        viewModelScope.launch {
            try {
                mediaCatalogReader(episode.offline).loadEpisode(episode.id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                _loadFailed.value = true
            }
        }
    }

    fun selectEpisode(episodeId: String?) {
        val id = episodeId?.let { runCatching { UUID.fromString(it) }.getOrNull() } ?: return
        val current = _episode.value ?: return
        if (id == current.id) return
        viewModelScope.launch {
            val episode = mediaCatalogReader(current.offline).getEpisode(id).first()
            if (episode == null || episode.seriesId != current.seriesId) return@launch
            _episode.value = EpisodeDto(
                id = episode.id,
                seasonId = episode.seasonId,
                seriesId = episode.seriesId,
                offline = current.offline,
            )
        }
    }

    fun markAsWatched(watched: Boolean) {
        val episodeId = _episode.value?.id ?: return
        viewModelScope.launch {
            mediaMetadataUpdater.markAsWatched(episodeId, watched)
        }
    }

    fun setFavorite(favorite: Boolean) {
        val mediaId = _episode.value?.id ?: return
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
        val episodeId = _episode.value?.id ?: return
        viewModelScope.launch {
            when (downloadState.value) {
                is DownloadState.NotDownloaded, is DownloadState.Failed -> {
                    mediaDownloadManager.downloadEpisode(episodeId)
                }
                is DownloadState.Downloading -> {
                    mediaDownloadManager.cancelEpisodeDownload(episodeId)
                }
                is DownloadState.Downloaded -> {
                    mediaDownloadManager.cancelEpisodeDownload(episodeId)
                    if (_episode.value?.offline == true) {
                        navigationManager.pop()
                    }
                }
            }
        }
    }

    private fun mediaCatalogReader(offline: Boolean): LocalMediaRepository {
        return if (offline) offlineMediaCatalogReader else defaultMediaCatalogReader
    }
}
