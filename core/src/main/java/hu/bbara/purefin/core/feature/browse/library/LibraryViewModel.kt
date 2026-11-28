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
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val homeRepository: HomeRepository,
    private val navigationManager: NavigationManager,
    private val mediaMetadataUpdater: MediaMetadataUpdater,
) : ViewModel() {

    private val selectedLibrary = MutableStateFlow<UUID?>(null)

    private val _sortState = MutableStateFlow(LibrarySortState())
    val sortState: StateFlow<LibrarySortState> = _sortState.asStateFlow()

    val contents: StateFlow<List<MediaUiModel>> = combine(selectedLibrary, homeRepository.libraries, _sortState) {
        libraryId, libraries, sortState ->
        if (libraryId == null) {
            return@combine emptyList()
        }
        val library = libraries.find { it.id == libraryId } ?: return@combine emptyList()
        when (library.type) {
            LibraryKind.SERIES -> library.series!!
                .filter { series ->
                    when (sortState.filter) {
                        LibraryFilter.ALL -> true
                        LibraryFilter.UNWATCHED -> series.unwatchedEpisodeCount > 0
                        LibraryFilter.FAVORITES -> series.favorite
                    }
                }
                .sortedWith(
                    sortComparator(
                        sortState,
                        name = { it.name },
                        dateAdded = { it.dateAdded },
                        year = { it.year },
                        rating = { it.communityRating },
                    )
                )
                .map { series -> SeriesUiModel(series) }
            LibraryKind.MOVIES -> library.movies!!
                .filter { movie ->
                    when (sortState.filter) {
                        LibraryFilter.ALL -> true
                        LibraryFilter.UNWATCHED -> !movie.watched
                        LibraryFilter.FAVORITES -> movie.favorite
                    }
                }
                .sortedWith(
                    sortComparator(
                        sortState,
                        name = { it.title },
                        dateAdded = { it.dateAdded },
                        year = { it.year },
                        rating = { it.communityRating },
                    )
                )
                .map { movie -> MovieUiModel(movie) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun setSort(option: LibrarySortOption) {
        _sortState.update { state ->
            if (state.sort == option) {
                state.copy(descending = !state.descending)
            } else {
                state.copy(sort = option, descending = option != LibrarySortOption.NAME)
            }
        }
    }

    fun setFilter(filter: LibraryFilter) {
        _sortState.update { it.copy(filter = filter) }
    }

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

private val leadingArticle = Regex("^(the|an|a)\\s+", RegexOption.IGNORE_CASE)

private fun sortableName(name: String): String = name.trim().replace(leadingArticle, "").lowercase()

/** Items with a missing sort value are placed last regardless of direction. */
private fun <T> sortComparator(
    state: LibrarySortState,
    name: (T) -> String,
    dateAdded: (T) -> Instant?,
    year: (T) -> String,
    rating: (T) -> Float?,
): Comparator<T> {
    val nameComparator = Comparator<T> { a, b -> sortableName(name(a)).compareTo(sortableName(name(b))) }
    val primary: Comparator<T> = when (state.sort) {
        LibrarySortOption.NAME -> if (state.descending) nameComparator.reversed() else nameComparator
        LibrarySortOption.DATE_ADDED -> nullsLastBy(state.descending) { dateAdded(it) }
        LibrarySortOption.RELEASE_YEAR -> nullsLastBy(state.descending) { year(it).toIntOrNull() }
        LibrarySortOption.RATING -> nullsLastBy(state.descending) { rating(it) }
    }
    return primary.then(nameComparator)
}

private fun <T, V : Comparable<V>> nullsLastBy(descending: Boolean, selector: (T) -> V?): Comparator<T> {
    val valueComparator: Comparator<V> = if (descending) reverseOrder() else naturalOrder()
    return compareBy(nullsLast(valueComparator), selector)
}
