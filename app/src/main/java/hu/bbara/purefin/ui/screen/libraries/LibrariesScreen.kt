package hu.bbara.purefin.ui.screen.libraries

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.res.stringResource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import hu.bbara.purefin.R
import hu.bbara.purefin.core.data.HomeLoadState
import hu.bbara.purefin.core.model.LibraryUiModel
import hu.bbara.purefin.ui.screen.AppBottomBar
import hu.bbara.purefin.ui.screen.home.components.rememberDefaultTopBarScrollBehavior
import hu.bbara.purefin.ui.screen.libraries.components.LibrariesContent
import hu.bbara.purefin.ui.screen.libraries.components.LibrariesTopBar
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrariesScreen(
    items: List<LibraryUiModel>,
    onLibrarySelected: (LibraryUiModel) -> Unit,
    onSearchClick: () -> Unit,
    loadState: HomeLoadState,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onCheckForUpdates: () -> Unit,
    isCheckingForUpdates: Boolean,
    onSettingsClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onSwitchAccountClick: () -> Unit,
    snackbarHostState: SnackbarHostState,
    selectedTab: Int,
    isOnline: Boolean,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val topBarScrollBehavior = rememberDefaultTopBarScrollBehavior()
    val gridState = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val refreshFailedMessage = stringResource(R.string.browse_refresh_failed)
    val retryLabel = stringResource(R.string.browse_retry)

    // Cached libraries stay on screen when a refresh fails; offline is already announced by the banner.
    LaunchedEffect(loadState, items.isNotEmpty(), isOnline) {
        if (loadState == HomeLoadState.FAILED && items.isNotEmpty() && isOnline) {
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
            LibrariesTopBar(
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
                            gridState.animateScrollToItem(0)
                            topBarScrollBehavior.state.contentOffset = 0f
                        }
                    } else {
                        onTabSelected(index)
                    }
                }
            )
        }
    ) { innerPadding ->
        LibrariesContent(
            items = items,
            loadState = loadState,
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            onLibrarySelected = onLibrarySelected,
            gridState = gridState,
            modifier = Modifier.padding(innerPadding)
        )
    }
}
