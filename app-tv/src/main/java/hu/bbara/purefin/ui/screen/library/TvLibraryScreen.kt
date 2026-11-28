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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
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
    val showEmptyState = rememberSettledEmpty(libraryItems.value.isEmpty())

    Scaffold(
        modifier = modifier,
        topBar = {
            TvLibraryTopBar(
                title = library.name
            )
        }
    ) { innerPadding ->
        if (showEmptyState) {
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
