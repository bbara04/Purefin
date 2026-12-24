package hu.bbara.purefin.ui.screen.home.components.library

import hu.bbara.purefin.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.ui.common.header.SectionHeader
import hu.bbara.purefin.ui.common.media.homeMediaSharedBoundsKey
import hu.bbara.purefin.core.model.LibraryUiModel
import hu.bbara.purefin.core.model.MediaUiModel

@Composable
fun LibraryPosterSection(
    library: LibraryUiModel,
    items: List<MediaUiModel>,
    onLibrarySelected: (LibraryUiModel) -> Unit,
    onMediaSelected: (MediaUiModel) -> Unit,
    onMarkAsWatched: (MediaUiModel, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return

    val listState = rememberLazyListState()

    LaunchedEffect(items) {
        listState.scrollToItem(index = 0)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = modifier
    ) {
        SectionHeader(
            title = library.name,
            actionLabel = stringResource(R.string.browse_see_all),
            onActionClick = { onLibrarySelected(library) }
        )
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("$HomeLibraryRowTagPrefix${library.id}"),
            state = listState
        ) {
            itemsIndexed(items = items, key = { _, item -> item.id }) { index, item ->
                HomeBrowseCard(
                    uiModel = item,
                    sharedBoundsKey = homeMediaSharedBoundsKey(
                        origin = "library-${library.id}-$index",
                        mediaId = item.id
                    ),
                    onMediaSelected = onMediaSelected,
                    onMarkAsWatched = onMarkAsWatched,
                    modifier = Modifier.testTag("$HomeLibraryItemTagPrefix${library.id}-$index")
                )
            }
        }
    }
}

internal const val HomeLibraryRowTagPrefix = "home-library-row-"
internal const val HomeLibraryItemTagPrefix = "home-library-item-"
