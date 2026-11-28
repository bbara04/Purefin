package hu.bbara.purefin.core.feature.browse.library

enum class LibrarySortOption { NAME, DATE_ADDED, RELEASE_YEAR, RATING }

enum class LibraryFilter { ALL, UNWATCHED, FAVORITES }

data class LibrarySortState(
    val sort: LibrarySortOption = LibrarySortOption.NAME,
    val descending: Boolean = false,
    val filter: LibraryFilter = LibraryFilter.ALL,
)
