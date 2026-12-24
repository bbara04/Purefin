package hu.bbara.purefin.core.feature.browse.library

import kotlinx.coroutines.flow.map
import java.text.Normalizer
import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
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
    @param:ApplicationContext private val context: Context,
) : ViewModel() {

    private val selectedLibrary = MutableStateFlow<UUID?>(null)

    private val _sortState = MutableStateFlow(LibrarySortState())
    val sortState: StateFlow<LibrarySortState> = _sortState.asStateFlow()

    val loadState = homeRepository.loadState

    private val library = combine(selectedLibrary, homeRepository.libraries) { libraryId, libraries ->
        libraries.find { it.id == libraryId }
    }

    val libraryName: StateFlow<String> = library.map { it?.name.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), "")

    /** Number of items before filtering, null until the library is known. */
    val totalCount: StateFlow<Int?> = library.map { it?.let { library -> library.series?.size ?: library.movies?.size ?: 0 } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val genres: StateFlow<List<String>> = library.map { library ->
        val genres = library?.series?.flatMap { it.genres } ?: library?.movies?.flatMap { it.genres }
        genres.orEmpty().distinct().sorted()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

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
                .filter { series -> sortState.matches(series.name, series.genres) }
                .sortedWith(
                    sortComparator(
                        sortState,
                        name = { it.name },
                        dateAdded = { it.dateAdded },
                        year = { it.year },
                        rating = { it.communityRating },
                    )
                )
                .map { series -> SeriesUiModel(series, context.resources) }
            LibraryKind.MOVIES -> library.movies!!
                .filter { movie ->
                    when (sortState.filter) {
                        LibraryFilter.ALL -> true
                        LibraryFilter.UNWATCHED -> !movie.watched
                        LibraryFilter.FAVORITES -> movie.favorite
                    }
                }
                .filter { movie -> sortState.matches(movie.title, movie.genres) }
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

    fun toggleGenre(genre: String) {
        _sortState.update { state ->
            state.copy(genres = if (genre in state.genres) state.genres - genre else state.genres + genre)
        }
    }

    fun setQuery(query: String) {
        _sortState.update { it.copy(query = query) }
    }

    fun clearFilters() {
        _sortState.update { it.copy(filter = LibraryFilter.ALL, genres = emptySet(), query = "") }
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
        if (selectedLibrary.value != libraryId) {
            _sortState.update { it.copy(genres = emptySet(), query = "") }
        }
        selectedLibrary.value = libraryId
    }
}

private val leadingArticle = Regex("^(the|an|a)\\s+", RegexOption.IGNORE_CASE)

private val combiningMarks = Regex("\\p{Mn}+")

private fun foldDiacritics(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(combiningMarks, "").lowercase()

private fun sortableName(name: String): String = foldDiacritics(name.trim().replace(leadingArticle, ""))

/** The letter an item is filed under when sorted by name; '#' for anything that is not a letter. */
fun libraryIndexLetter(name: String): Char {
    val first = sortableName(name).firstOrNull()?.uppercaseChar()
    return if (first != null && first in 'A'..'Z') first else '#'
}

/** Genres are matched as "any of the selected". */
private fun LibrarySortState.matches(name: String, itemGenres: List<String>): Boolean =
    (genres.isEmpty() || itemGenres.any { it in genres }) &&
        (query.isBlank() || foldDiacritics(name).contains(foldDiacritics(query.trim())))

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
