package hu.bbara.purefin.ui.screen.home

import kotlinx.coroutines.launch
import hu.bbara.purefin.core.data.HomeLoadState
import hu.bbara.purefin.R
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import hu.bbara.purefin.core.model.LibraryUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.ui.screen.AppBottomBar
import hu.bbara.purefin.ui.screen.home.components.HomeContent
import hu.bbara.purefin.ui.screen.home.components.HomeTopBar
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    loadState: HomeLoadState,
    resolvePlayableId: suspend (MediaUiModel) -> UUID?,
    libraries: List<LibraryUiModel>,
    libraryContent: Map<UUID, List<MediaUiModel>>,
    suggestions: List<MediaUiModel>,
    continueWatching: List<MediaUiModel>,
    nextUp: List<MediaUiModel>,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onMediaSelected: (MediaUiModel) -> Unit,
    onLibrarySelected: (LibraryUiModel) -> Unit,
    onMarkWatched: (MediaUiModel, Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    isCheckingForUpdates: Boolean,
    onSettingsClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onSwitchAccountClick: () -> Unit = {},
    onSearchClick: () -> Unit,
    snackbarHostState: SnackbarHostState,
    selectedTab: Int,
    isOnline: Boolean,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val topBarScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val refreshFailedMessage = stringResource(R.string.browse_refresh_failed)
    val retryLabel = stringResource(R.string.browse_retry)
    val hasContent = libraryContent.isNotEmpty() || continueWatching.isNotEmpty() || nextUp.isNotEmpty() || suggestions.isNotEmpty()

    // Cached content stays on screen when a refresh fails; offline is already announced by the banner.
    LaunchedEffect(loadState, hasContent, isOnline) {
        if (loadState == HomeLoadState.FAILED && hasContent && isOnline) {
            val result = snackbarHostState.showSnackbar(
                message = refreshFailedMessage,
                actionLabel = retryLabel,
                duration = SnackbarDuration.Long
            )
            if (result == SnackbarResult.ActionPerformed) onRefresh()
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(topBarScrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            HomeTopBar(
                onSearchClick = onSearchClick,
                onCheckForUpdates = onCheckForUpdates,
                isCheckingForUpdates = isCheckingForUpdates,
                onSettingsClick = onSettingsClick,
                onLogoutClick = onLogoutClick,
                onSwitchAccountClick = onSwitchAccountClick,
                scrollBehavior = topBarScrollBehavior
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            AppBottomBar(
                selectedTab = selectedTab,
                isOnline = isOnline,
                onTabSelected = { index ->
                    if (index == selectedTab) {
                        scope.launch {
                            listState.animateScrollToItem(0)
                            topBarScrollBehavior.state.heightOffset = 0f
                            topBarScrollBehavior.state.contentOffset = 0f
                        }
                    } else {
                        onTabSelected(index)
                    }
                }
            )
        }
    ) { innerPadding ->
        HomeContent(
            listState = listState,
            loadState = loadState,
            resolvePlayableId = resolvePlayableId,
            libraries = libraries,
            libraryContent = libraryContent,
            suggestions = suggestions,
            continueWatching = continueWatching,
            nextUp = nextUp,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            onMediaSelected = onMediaSelected,
            onLibrarySelected = onLibrarySelected,
            onBrowseLibrariesClick = { onTabSelected(1) },
            onMarkAsWatched = onMarkWatched,
            modifier = Modifier.padding(innerPadding)
        )
    }
}
