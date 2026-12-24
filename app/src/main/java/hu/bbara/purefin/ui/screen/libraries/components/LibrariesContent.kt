package hu.bbara.purefin.ui.screen.libraries.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.R
import hu.bbara.purefin.core.data.HomeLoadState
import hu.bbara.purefin.core.model.LibraryUiModel
import hu.bbara.purefin.ui.common.ErrorState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun LibrariesContent(
    items: List<LibraryUiModel>,
    loadState: HomeLoadState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onLibrarySelected: (LibraryUiModel) -> Unit,
    gridState: LazyGridState,
    modifier: Modifier = Modifier,
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier.testTag(LibrariesOverviewGridTag)
    ) {
        BoxWithConstraints {
            val minCellSize = if (maxWidth >= 600.dp) 220.dp else 160.dp

            // States live inside the grid so that they can be pulled to refresh too.
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = minCellSize),
                state = gridState,
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (items.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(this@BoxWithConstraints.maxHeight - 32.dp)
                        ) {
                            when (loadState) {
                                HomeLoadState.LOADING -> LoadingIndicator()
                                HomeLoadState.FAILED -> ErrorState(
                                    message = stringResource(R.string.browse_libraries_failed),
                                    onRetry = onRefresh,
                                    modifier = Modifier.fillMaxSize()
                                )
                                HomeLoadState.LOADED -> Text(
                                    text = stringResource(R.string.browse_no_libraries),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                            }
                        }
                    }
                }
                items(items, key = { it.id }) { item ->
                    LibraryListItem(
                        uiModel = item,
                        onClick = { onLibrarySelected(item) },
                        modifier = Modifier.testTag("$LibrariesOverviewItemTagPrefix${item.id}")
                    )
                }
            }
        }
    }
}

internal const val LibrariesOverviewGridTag = "libraries-overview-grid"
internal const val LibrariesOverviewItemTagPrefix = "libraries-overview-item-"
