package hu.bbara.purefin.core.feature.browse.library

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import hu.bbara.purefin.core.data.HomeRepository
import hu.bbara.purefin.core.data.MediaMetadataUpdater
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.core.model.MovieUiModel
import hu.bbara.purefin.core.model.SeriesUiModel
import hu.bbara.purefin.core.navigation.EpisodeDto
import hu.bbara.purefin.core.navigation.MovieDto
import hu.bbara.purefin.core.navigation.NavigationManager
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.core.navigation.SeriesDto
import hu.bbara.purefin.model.LibraryKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    private val navigationManager: NavigationManager,
    private val mediaMetadataUpdater: MediaMetadataUpdater,
) : ViewModel() {

    private val selectedLibrary = MutableStateFlow<UUID?>(null)

    val contents: StateFlow<List<MediaUiModel>> = combine(selectedLibrary, homeRepository.libraries) {
        libraryId, libraries ->
        if (libraryId == null) {
            return@combine emptyList()
        }
        val library = libraries.find { it.id == libraryId } ?: return@combine emptyList()
        when (library.type) {
            LibraryKind.SERIES -> library.series!!.map { series ->
                SeriesUiModel(series)
            }
            LibraryKind.MOVIES -> library.movies!!.map { movie ->
                MovieUiModel(movie)
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch { homeRepository.ensureReady() }
    }

    fun onMovieSelected(movieId: UUID) {
        navigationManager.navigate(
            Route.MovieRoute(
                MovieDto(
                    id = movieId,
                )
        ))
    }

    fun onSeriesSelected(seriesId: UUID) {
        viewModelScope.launch {
            navigationManager.navigate(
                Route.SeriesRoute(
                    SeriesDto(
                        id = seriesId,
                    )
            ))
        }
    }

    fun onEpisodeSelected(seriesId: UUID, seasonId: UUID, episodeId: UUID) {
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

    fun markAsWatched(mediaUiModel: MediaUiModel, watched: Boolean) {
        viewModelScope.launch {
            try {
                mediaMetadataUpdater.markAsWatched(mediaUiModel.id, watched)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibraryViewModel", "Mark as watched failed", e)
            }
        }
    }

    fun onBack() {
        navigationManager.pop()
    }

    fun retry() {
        viewModelScope.launch {
            try {
                homeRepository.refreshHomeData()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w("LibraryViewModel", "Library refresh failed", e)
            }
        }
    }

    fun selectLibrary(libraryId: UUID) {
        selectedLibrary.value = libraryId
    }
}
