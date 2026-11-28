package hu.bbara.purefin.ui.screen.library

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.FilterChip
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import hu.bbara.purefin.core.feature.browse.library.LibraryFilter
import hu.bbara.purefin.core.feature.browse.library.LibrarySortOption
import hu.bbara.purefin.core.feature.browse.library.LibrarySortState
import hu.bbara.purefin.core.feature.browse.library.LibraryViewModel
import hu.bbara.purefin.core.navigation.LibraryDto
import hu.bbara.purefin.tv.R
import hu.bbara.purefin.ui.common.TvErrorState
import hu.bbara.purefin.ui.common.rememberSettledEmpty
import hu.bbara.purefin.ui.screen.waiting.PurefinWaitingScreen
import hu.bbara.purefin.ui.common.card.PosterCard
import hu.bbara.purefin.core.model.MediaUiModel

@Composable
fun TvLibraryScreen(
    library: LibraryDto,
    onMediaSelected: (MediaUiModel) -> Unit,
    onRefresh: () -> Unit,
    viewModel: LibraryViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    LaunchedEffect(library) {
        viewModel.selectLibrary(libraryId = library.id)
    }

    val libraryItems = viewModel.contents.collectAsStateWithLifecycle()
    val sortState = viewModel.sortState.collectAsStateWithLifecycle()
    val showEmptyState = rememberSettledEmpty(libraryItems.value.isEmpty())
    // An empty list under an active filter is a filter result, not a load failure.
    val filterActive = sortState.value.filter != LibraryFilter.ALL

    Scaffold(
        modifier = modifier,
        topBar = {
            TvLibraryTopBar(
                title = library.name
            )
        }
    ) { innerPadding ->
        if (filterActive) {
            TvLibraryContent(
                libraryItems = libraryItems.value,
                onMediaSelected = onMediaSelected,
                sortState = sortState.value,
                onSortSelected = viewModel::setSort,
                onFilterSelected = viewModel::setFilter,
                modifier = Modifier.padding(innerPadding)
            )
        } else if (showEmptyState) {
            TvErrorState(
                message = stringResource(R.string.tv_library_error_message),
                onRetry = onRefresh,
                modifier = Modifier.padding(innerPadding)
            )
        } else if (libraryItems.value.isEmpty()) {
            PurefinWaitingScreen(modifier = Modifier.padding(innerPadding))
        } else {
            TvLibraryContent(
                libraryItems = libraryItems.value,
                onMediaSelected = onMediaSelected,
                sortState = sortState.value,
                onSortSelected = viewModel::setSort,
                onFilterSelected = viewModel::setFilter,
                modifier = Modifier.padding(innerPadding)
            )
        }
    }
}

@Composable
private fun TvLibraryTopBar(
    title: String
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TvLibraryContent(
    libraryItems: List<MediaUiModel>,
    onMediaSelected: (MediaUiModel) -> Unit,
    sortState: LibrarySortState,
    onSortSelected: (LibrarySortOption) -> Unit,
    onFilterSelected: (LibraryFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyGridState()
    val focusRequester = remember { FocusRequester() }
    // Survives navigation so returning from a detail screen refocuses the item that was left.
    var focusedItemId by rememberSaveable { mutableStateOf<String?>(null) }
    val targetItemId = focusedItemId ?: libraryItems.firstOrNull()?.id?.toString()
    var initialFocusApplied by remember { mutableStateOf(false) }

    LaunchedEffect(libraryItems.isNotEmpty()) {
        if (!initialFocusApplied && libraryItems.isNotEmpty()) {
            val targetIndex = libraryItems.indexOfFirst { it.id.toString() == targetItemId }
            if (targetIndex >= 0) {
                gridState.scrollToItem(targetIndex)
                runCatching { focusRequester.requestFocus() }
                initialFocusApplied = true
            }
        }
    }

    Column(modifier = modifier) {
        TvLibrarySortFilterRow(
            state = sortState,
            onSortSelected = onSortSelected,
            onFilterSelected = onFilterSelected,
        )
        if (libraryItems.isEmpty()) {
            Text(
                text = stringResource(R.string.tv_library_filter_empty),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(16.dp)
            )
        }
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 180.dp),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .focusRestorer(focusRequester)
                .focusGroup()
        ) {
            items(libraryItems, key = { item -> item.id }) { item ->
                PosterCard(
                    item = item,
                    posterWidth = 160.dp,
                    imageModifier = if (item.id.toString() == targetItemId) {
                        Modifier.focusRequester(focusRequester)
                    } else {
                        Modifier
                    },
                    onFocusedItem = { focusedItemId = it.id.toString() },
                    onMovieSelected = { onMediaSelected(item) },
                    onSeriesSelected = { onMediaSelected(item) },
                    onEpisodeSelected = { _, _, _ -> onMediaSelected(item) }
                )
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TvLibrarySortFilterRow(
    state: LibrarySortState,
    onSortSelected: (LibrarySortOption) -> Unit,
    onFilterSelected: (LibraryFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.focusGroup()
    ) {
        items(LibrarySortOption.entries) { option ->
            val selected = state.sort == option
            FilterChip(
                selected = selected,
                onClick = { onSortSelected(option) },
                leadingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = if (state.descending) Icons.Outlined.ArrowDownward else Icons.Outlined.ArrowUpward,
                            contentDescription = stringResource(
                                if (state.descending) R.string.library_sort_descending else R.string.library_sort_ascending
                            ),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                } else {
                    null
                },
            ) {
                Text(stringResource(option.labelRes()))
            }
        }
        items(LibraryFilter.entries) { filter ->
            FilterChip(
                selected = state.filter == filter,
                onClick = { onFilterSelected(filter) },
            ) {
                Text(stringResource(filter.labelRes()))
            }
        }
    }
}

private fun LibrarySortOption.labelRes(): Int = when (this) {
    LibrarySortOption.NAME -> R.string.library_sort_name
    LibrarySortOption.DATE_ADDED -> R.string.library_sort_date_added
    LibrarySortOption.RELEASE_YEAR -> R.string.library_sort_release_year
    LibrarySortOption.RATING -> R.string.library_sort_rating
}

private fun LibraryFilter.labelRes(): Int = when (this) {
    LibraryFilter.ALL -> R.string.library_filter_all
    LibraryFilter.UNWATCHED -> R.string.library_filter_unwatched
    LibraryFilter.FAVORITES -> R.string.library_filter_favorites
}
