@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package hu.bbara.purefin.ui.screen.home.components

import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.core.model.LibraryUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import java.util.UUID

internal const val TvHomeInitialFocusTag = "tv-home-initial-focus-item"
internal const val TvHomeContentViewportTag = "tv-home-content-viewport"
private const val TvHomeContinueWatchingRowKey = "tv-home-continue-watching"
private const val TvHomeNextUpRowKey = "tv-home-next-up"

@Composable
fun TvHomeContent(
    libraries: List<LibraryUiModel>,
    libraryContent: Map<UUID, List<MediaUiModel>>,
    continueWatching: List<MediaUiModel>,
    nextUp: List<MediaUiModel>,
    onMediaFocused: (MediaUiModel) -> Unit,
    onMediaSelected: (MediaUiModel) -> Unit,
    contentPadding: PaddingValues = PaddingValues(bottom = 32.dp),
    modifier: Modifier = Modifier,
) {
    val topOffsetPx = with(LocalDensity.current) { TvHomeFocusedItemTopOffset.toPx() }
    val hasContinueWatching = continueWatching.isNotEmpty()
    val hasNextUp = nextUp.isNotEmpty()
    val hasLibraryItems = libraries.any { libraryContent[it.id].orEmpty().isNotEmpty() }
    val hasVisibleContent = hasContinueWatching || hasNextUp
    val hasInitialFocusableItem = hasContinueWatching || hasNextUp || hasLibraryItems
    val initialFocusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    var initialFocusApplied by remember { mutableStateOf(false) }
    // Survives navigation so returning from a detail screen refocuses the row that was left.
    var lastFocusedRowKey by rememberSaveable { mutableStateOf<String?>(null) }
    val rowKeys = buildList {
        if (hasContinueWatching) add(TvHomeContinueWatchingRowKey)
        if (hasNextUp) add(TvHomeNextUpRowKey)
        libraries.forEach { add(it.id.toString()) }
    }
    val restoredRowRequester = remember { FocusRequester() }
    val restoredRowIndex = rowKeys.indexOf(lastFocusedRowKey)

    fun rowModifier(rowKey: String): Modifier =
        Modifier
            .onFocusChanged { if (it.hasFocus) lastFocusedRowKey = rowKey }
            .then(if (rowKey == lastFocusedRowKey) Modifier.focusRequester(restoredRowRequester) else Modifier)

    LaunchedEffect(hasInitialFocusableItem, initialFocusApplied) {
        if (!initialFocusApplied && hasInitialFocusableItem) {
            if (restoredRowIndex >= 0) {
                listState.scrollToItem(restoredRowIndex)
                runCatching { restoredRowRequester.requestFocus() }
                    .onFailure { initialFocusRequester.requestFocus() }
            } else {
                initialFocusRequester.requestFocus()
            }
            initialFocusApplied = true
        }
    }

    CompositionLocalProvider(
        LocalBringIntoViewSpec provides tvHomeColumnBringIntoViewSpec(topOffsetPx)
    ) {
        LazyColumn(
            state = listState,
            modifier = modifier
                .fillMaxSize()
                .focusRequester(initialFocusRequester),
            verticalArrangement = Arrangement.spacedBy(24.dp),
            contentPadding = contentPadding
        ) {
            if (hasContinueWatching) {
                item(key = "tv-home-continue-watching") {
                    TvContinueWatchingSection(
                        items = continueWatching,
                        modifier = rowModifier(TvHomeContinueWatchingRowKey),
                        onFocusedItem = onMediaFocused,
                        onMediaSelected = onMediaSelected,
                    )
                }
            }

            if (hasNextUp) {
                item(key = "tv-home-next-up") {
                    TvNextUpSection(
                        items = nextUp,
                        modifier = rowModifier(TvHomeNextUpRowKey),
                        onFocusedItem = onMediaFocused,
                        onMediaSelected = onMediaSelected,
                    )
                }
            }

            itemsIndexed(
                items = libraries,
                key = { _, library -> library.id }
            ) { _, library ->
                TvLibraryPosterSection(
                    title = library.name,
                    items = libraryContent[library.id].orEmpty(),
                    modifier = rowModifier(library.id.toString()),
                    onFocusedItem = onMediaFocused,
                    onMediaSelected = onMediaSelected
                )
            }

            if (hasVisibleContent) {
                item(key = "tv-home-trailing-space") {
                    Spacer(modifier = Modifier.height(TvHomeBringIntoViewTrailingSpace))
                }
            }
        }
    }
}
