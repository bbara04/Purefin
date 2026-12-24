package hu.bbara.purefin.core.feature.browse.library

enum class LibrarySortOption { NAME, DATE_ADDED, RELEASE_YEAR, RATING }

enum class LibraryFilter { ALL, UNWATCHED, FAVORITES }

data class LibrarySortState(
    val sort: LibrarySortOption = LibrarySortOption.NAME,
    val descending: Boolean = false,
    val filter: LibraryFilter = LibraryFilter.ALL,
    val genres: Set<String> = emptySet(),
    val query: String = "",
) {
    /** True when something other than the sort order hides items. */
    val isFiltering: Boolean
        get() = filter != LibraryFilter.ALL || genres.isNotEmpty() || query.isNotBlank()
}
