package hu.bbara.purefin.ui.screen.library

import kotlinx.coroutines.launch
import hu.bbara.purefin.ui.common.card.PosterGridMinCellWidth
import hu.bbara.purefin.ui.common.card.PosterGridCard
import hu.bbara.purefin.core.feature.browse.library.libraryIndexLetter
import hu.bbara.purefin.core.feature.browse.library.LibrarySortOption
import hu.bbara.purefin.core.feature.browse.library.LibrarySortState
import hu.bbara.purefin.core.data.HomeLoadState
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.Text
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.browse.library.LibraryFilter
import hu.bbara.purefin.ui.screen.library.components.LibrarySortFilterSheet
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import hu.bbara.purefin.core.feature.browse.library.LibraryViewModel
import hu.bbara.purefin.core.model.EpisodeUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.core.model.MovieUiModel
import hu.bbara.purefin.core.model.SeriesUiModel
import hu.bbara.purefin.core.navigation.LibraryDto
import hu.bbara.purefin.ui.common.ErrorState
import hu.bbara.purefin.ui.model.MediaAction
import hu.bbara.purefin.ui.screen.home.components.rememberDefaultTopBarScrollBehavior
import hu.bbara.purefin.ui.screen.library.components.LibraryTopBar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibraryScreen(
    library: LibraryDto,
    viewModel: LibraryViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    LaunchedEffect(library) {
        viewModel.selectLibrary(libraryId = library.id)
    }

    val libraryItems by viewModel.contents.collectAsStateWithLifecycle()
    val sortState by viewModel.sortState.collectAsStateWithLifecycle()
    val loadState by viewModel.loadState.collectAsStateWithLifecycle()
    val libraryName by viewModel.libraryName.collectAsStateWithLifecycle()
    val totalCount by viewModel.totalCount.collectAsStateWithLifecycle()
    val genres by viewModel.genres.collectAsStateWithLifecycle()
    var showSortSheet by remember { mutableStateOf(false) }
    var showSearch by rememberSaveable { mutableStateOf(false) }
    val topBarScrollBehavior = rememberDefaultTopBarScrollBehavior()

    Scaffold(
        modifier = modifier
            .testTag(LibraryScreenTag)
            .nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            LibraryTopBar(
                onBack = { viewModel.onBack() },
                onFilterClick = { showSortSheet = true },
                onSearchClick = {
                    if (showSearch) viewModel.setQuery("")
                    showSearch = !showSearch
                },
                title = libraryName,
                subtitle = totalCount?.let {
                    pluralStringResource(R.plurals.browse_item_count, libraryItems.size, libraryItems.size)
                },
                filterActive = sortState.filter != LibraryFilter.ALL || sortState.genres.isNotEmpty(),
                scrollBehavior = topBarScrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            if (showSearch) {
                LibrarySearchField(
                    query = sortState.query,
                    onQueryChange = viewModel::setQuery,
                    onClose = {
                        viewModel.setQuery("")
                        showSearch = false
                    }
                )
            }
            when {
                libraryItems.isNotEmpty() -> LibraryPosterGrid(
                    libraryItems = libraryItems,
                    onMarkAsWatched = viewModel::markAsWatched,
                    sortState = sortState,
                    showIndexRail = sortState.sort == LibrarySortOption.NAME &&
                        libraryItems.size > INDEX_RAIL_MIN_ITEMS,
                )
                (totalCount ?: 0) > 0 && sortState.isFiltering -> LibraryMessage(
                    message = stringResource(R.string.browse_no_results),
                    actionLabel = stringResource(R.string.browse_clear_filters),
                    onAction = {
                        viewModel.clearFilters()
                        showSearch = false
                    }
                )
                loadState == HomeLoadState.FAILED -> ErrorState(
                    message = stringResource(R.string.browse_library_failed),
                    onRetry = viewModel::retry
                )
                loadState == HomeLoadState.LOADED && totalCount == 0 -> LibraryMessage(
                    message = stringResource(R.string.browse_library_empty),
                    actionLabel = stringResource(R.string.browse_refresh),
                    onAction = viewModel::retry
                )
                else -> Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    LoadingIndicator()
                }
            }
        }
    }

    if (showSortSheet) {
        LibrarySortFilterSheet(
            state = sortState,
            onSortSelected = viewModel::setSort,
            onFilterSelected = viewModel::setFilter,
            onDismiss = { showSortSheet = false },
            genres = genres,
            onGenreToggled = viewModel::toggleGenre,
        )
    }
}

@Composable
private fun LibrarySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClose: () -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    TextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.browse_search_library)) },
        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
        trailingIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.browse_close_search))
            }
        },
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent
        ),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .focusRequester(focusRequester)
    )
}

@Composable
private fun LibraryMessage(
    message: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        FilledTonalButton(onClick = onAction) {
            Text(actionLabel)
        }
    }
}

@Composable
internal fun LibraryPosterGrid(
    libraryItems: List<MediaUiModel>,
    modifier: Modifier = Modifier,
    onMarkAsWatched: (MediaUiModel, Boolean) -> Unit,
    sortState: LibrarySortState = LibrarySortState(),
    showIndexRail: Boolean = false,
    viewModel: LibraryViewModel = hiltViewModel()
) {
    val gridState = rememberLazyGridState()
    // Item keys would otherwise keep the old first item in view after a new sort or filter.
    var shownSortState by remember { mutableStateOf(sortState) }
    LaunchedEffect(libraryItems) {
        if (shownSortState != sortState) {
            shownSortState = sortState
            gridState.scrollToItem(0)
        }
    }
    val scope = rememberCoroutineScope()
    val markWatched = stringResource(R.string.browse_mark_watched)
    val markUnwatched = stringResource(R.string.browse_mark_unwatched)

    Row(
        modifier = modifier
            .testTag(LibraryPosterGridTag)
            .background(MaterialTheme.colorScheme.background)
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = PosterGridMinCellWidth),
            contentPadding = PaddingValues(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(libraryItems, key = { item -> item.id }) { item ->
                val popupActions = remember(item, onMarkAsWatched) {
                    listOf(
                        MediaAction(name = markWatched) { onMarkAsWatched(item, true) },
                        MediaAction(name = markUnwatched) { onMarkAsWatched(item, false) }
                    )
                }

                PosterGridCard(
                    imageUrl = item.primaryImageUrl,
                    title = item.primaryText,
                    subtitle = if (item is SeriesUiModel) item.year else item.secondaryText,
                    watched = item.watched,
                    unwatchedCount = (item as? SeriesUiModel)?.unwatchedEpisodeCount ?: 0,
                    progress = item.progress,
                    onClick = {
                        when (item) {
                            is MovieUiModel -> viewModel.onMovieSelected(item.id)
                            is SeriesUiModel -> viewModel.onSeriesSelected(item.id)
                            is EpisodeUiModel -> viewModel.onEpisodeSelected(item.seriesId, item.seasonId, item.id)
                        }
                    },
                    popupActions = popupActions,
                    modifier = Modifier.testTag("$LibraryPosterItemTagPrefix${item.id}")
                )
            }
        }
        if (showIndexRail) {
            IndexRail(
                items = libraryItems,
                onIndexSelected = { index -> scope.launch { gridState.scrollToItem(index) } }
            )
        }
    }
}

/** A-Z jump list beside the grid; it lists only the letters that have items, so targets stay large. */
@Composable
private fun IndexRail(
    items: List<MediaUiModel>,
    onIndexSelected: (Int) -> Unit
) {
    val letters = remember(items) {
        items.withIndex()
            .groupBy { libraryIndexLetter(it.value.primaryText) }
            .map { (letter, entries) -> letter to entries.first().index }
    }

    Column(
        modifier = Modifier
            .width(28.dp)
            .fillMaxHeight()
            .padding(vertical = 8.dp)
    ) {
        letters.forEach { (letter, index) ->
            val description = stringResource(R.string.browse_jump_to, letter.toString())
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f, fill = false)
                    .height(48.dp)
                    .fillMaxWidth()
                    .clickable(role = Role.Button, onClickLabel = description) { onIndexSelected(index) }
                    .semantics { contentDescription = description }
            ) {
                Text(
                    text = letter.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.clearAndSetSemantics {}
                )
            }
        }
    }
}

private const val INDEX_RAIL_MIN_ITEMS = 50

internal const val LibraryScreenTag = "library-screen"
internal const val LibraryPosterGridTag = "library-poster-grid"
internal const val LibraryPosterItemTagPrefix = "library-poster-item-"
