package hu.bbara.purefin.ui.screen

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.browse.home.AppViewModel
import hu.bbara.purefin.core.feature.update.AppUpdateInfo
import hu.bbara.purefin.core.feature.update.AppUpdateViewModel
import hu.bbara.purefin.navigation.LocalNavigationManager
import hu.bbara.purefin.ui.screen.account.AccountSwitcherSheet
import hu.bbara.purefin.ui.screen.download.DownloadsScreen
import hu.bbara.purefin.ui.screen.home.HomeScreen
import hu.bbara.purefin.ui.screen.libraries.LibrariesScreen
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Composable
fun AppScreen(
    viewModel: AppViewModel = hiltViewModel(),
    updateViewModel: AppUpdateViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    val libraries by viewModel.libraries.collectAsStateWithLifecycle()
    val homeLibraries by viewModel.homeLibraries.collectAsStateWithLifecycle()
    val libraryContent by viewModel.latestLibraryContent.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val continueWatching by viewModel.continueWatching.collectAsStateWithLifecycle()
    val nextUp by viewModel.nextUp.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val loadState by viewModel.loadState.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isCheckingConnection by viewModel.isCheckingConnection.collectAsStateWithLifecycle()
    val isCheckingForUpdates by updateViewModel.isCheckingForUpdates.collectAsStateWithLifecycle()
    val availableUpdate by updateViewModel.availableUpdate.collectAsStateWithLifecycle()
    val updateError by updateViewModel.updateError.collectAsStateWithLifecycle()
    val navigationManager = LocalNavigationManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var showAccountSheet by remember { mutableStateOf(false) }

    @Suppress("UNCHECKED_CAST")
    val backStack = rememberNavBackStack(AppTabRoute.Home) as NavBackStack<AppTabRoute>
    val currentRoute = backStack.lastOrNull() ?: AppTabRoute.Home
    val selectedTab = currentRoute.toTabIndex()

    LaunchedEffect(isOnline, currentRoute, backStack) {
        if (!isOnline && currentRoute != AppTabRoute.Downloads) {
            // Ignore transient offline states (startup/login probes) before leaving Home.
            delay(OFFLINE_REDIRECT_DELAY_MS)
            backStack.clear()
            backStack.add(AppTabRoute.Downloads)
        }
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onResumed()
        onPauseOrDispose { }
    }

    LaunchedEffect(updateViewModel) {
        updateViewModel.checkForUpdatesOnAppOpen()
    }

    LaunchedEffect(updateViewModel) {
        updateViewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val onTabSelected = remember(backStack, isOnline) {
        { selectedIndex: Int ->
            val route = if (isOnline) selectedIndex.toAppTabRoute() else AppTabRoute.Downloads
            if (backStack.lastOrNull() != route) {
                backStack.add(route)
            }
        }
    }

    val tabEntryProvider = entryProvider {
        entry<AppTabRoute.Home>(metadata = appTabMetadata(AppTabRoute.Home)) {
            HomeScreen(
                loadState = loadState,
                resolvePlayableId = viewModel::resolvePlayableId,
                libraries = homeLibraries,
                libraryContent = libraryContent,
                suggestions = suggestions,
                continueWatching = continueWatching,
                nextUp = nextUp,
                isRefreshing = isRefreshing,
                onRefresh = viewModel::onRefresh,
                onMediaSelected = viewModel::onMediaSelected,
                onLibrarySelected = { library ->
                    viewModel.onLibrarySelected(
                        library.id,
                        library.name
                    )
                },
                onMarkWatched = viewModel::markAsWatched,
                onCheckForUpdates = { updateViewModel.checkForUpdates() },
                isCheckingForUpdates = isCheckingForUpdates,
                onSettingsClick = viewModel::openSettings,
                onLogoutClick = { showLogoutDialog = true },
                onSwitchAccountClick = { showAccountSheet = true },
                onSearchClick = viewModel::openSearch,
                snackbarHostState = snackbarHostState,
                selectedTab = selectedTab,
                isOnline = isOnline,
                onTabSelected = onTabSelected,
                modifier = Modifier.fillMaxSize()
            )
        }
        entry<AppTabRoute.Libraries>(metadata = appTabMetadata(AppTabRoute.Libraries)) {
            LibrariesScreen(
                items = libraries,
                onLibrarySelected = { item -> viewModel.onLibrarySelected(item.id, item.name) },
                onSearchClick = viewModel::openSearch,
                loadState = loadState,
                isRefreshing = isRefreshing,
                onRefresh = viewModel::onRefresh,
                onCheckForUpdates = { updateViewModel.checkForUpdates() },
                isCheckingForUpdates = isCheckingForUpdates,
                onSettingsClick = viewModel::openSettings,
                onLogoutClick = { showLogoutDialog = true },
                onSwitchAccountClick = { showAccountSheet = true },
                snackbarHostState = snackbarHostState,
                selectedTab = selectedTab,
                isOnline = isOnline,
                onTabSelected = onTabSelected,
                modifier = Modifier.fillMaxSize()
            )
        }
        entry<AppTabRoute.Downloads>(metadata = appTabMetadata(AppTabRoute.Downloads)) {
            DownloadsScreen(
                selectedTab = selectedTab,
                isOnline = isOnline,
                onTabSelected = onTabSelected,
                modifier = Modifier.fillMaxSize()
            )
        }
    }

    BackHandler(enabled = backStack.size == 1) {
        navigationManager.pop()
    }

    Column(modifier = modifier.fillMaxSize()) {
        if (!isOnline) {
            OfflineBanner(
                isChecking = isCheckingConnection,
                onRetry = viewModel::checkConnection
            )
        }
        NavDisplay(
            backStack = backStack,
            onBack = {
                if (backStack.size > 1) {
                    backStack.removeLastOrNull()
                } else {
                    navigationManager.pop()
                }
            },
            entryDecorators = listOf(
                rememberSaveableStateHolderNavEntryDecorator()
            ),
            transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) },
            popTransitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(220)) },
            predictivePopTransitionSpec = { _ -> fadeIn(tween(220)) togetherWith fadeOut(tween(220)) },
            entryProvider = tabEntryProvider,
            // The banner already covers the status bar, so the screens below must not pad for it again.
            modifier = Modifier
                .weight(1f)
                .then(if (isOnline) Modifier else Modifier.consumeWindowInsets(WindowInsets.statusBars))
        )
    }

    availableUpdate?.let { update ->
        UpdateAvailableDialog(
            update = update,
            error = updateError,
            onAccept = updateViewModel::acceptUpdate,
            onDecline = updateViewModel::declineUpdate
        )
    }

    if (showAccountSheet) {
        AccountSwitcherSheet(onDismiss = { showAccountSheet = false })
    }

    if (showLogoutDialog) {
        LogoutDialog(
            onConfirm = {
                showLogoutDialog = false
                viewModel.logout()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }
}

@Serializable
private sealed interface AppTabRoute : NavKey {
    @Serializable
    data object Home : AppTabRoute

    @Serializable
    data object Libraries : AppTabRoute

    @Serializable
    data object Downloads : AppTabRoute
}

private fun AppTabRoute.toTabIndex(): Int = when (this) {
    AppTabRoute.Home -> 0
    AppTabRoute.Libraries -> 1
    AppTabRoute.Downloads -> 2
}

private fun Int.toAppTabRoute(): AppTabRoute = when (this) {
    0 -> AppTabRoute.Home
    1 -> AppTabRoute.Libraries
    2 -> AppTabRoute.Downloads
    else -> AppTabRoute.Home
}

private fun appTabMetadata(route: AppTabRoute): Map<String, Any> =
    mapOf(APP_TAB_INDEX_METADATA to route.toTabIndex())

private fun Map<String, Any>.appTabIndex(): Int =
    this[APP_TAB_INDEX_METADATA] as? Int ?: 0

@Composable
private fun UpdateAvailableDialog(
    update: AppUpdateInfo,
    error: String?,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val newVersion = versionLabel(update.versionName, update.versionCode)
    val currentVersion = versionLabel(update.currentVersionName, update.currentVersionCode)
    val releaseNotes = update.releaseNotes?.takeIf { it.isNotBlank() }

    AlertDialog(
        onDismissRequest = onDecline,
        title = { Text(stringResource(R.string.app_update_available_title)) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.app_update_available_message, newVersion, currentVersion))
                if (releaseNotes != null) {
                    Text(
                        text = stringResource(R.string.app_update_whats_new),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp)
                    )
                    Text(releaseNotes)
                }
                if (error != null) {
                    Text(
                        text = stringResource(R.string.app_update_failed_message, error),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAccept) {
                Text(if (error != null) stringResource(R.string.common_retry) else stringResource(R.string.app_update_install))
            }
        },
        dismissButton = {
            TextButton(onClick = onDecline) {
                Text(stringResource(R.string.app_update_not_now))
            }
        }
    )
}

private fun versionLabel(versionName: String?, versionCode: Long): String {
    val name = versionName?.takeIf { it.isNotBlank() && it != versionCode.toString() }
    return if (name == null) versionCode.toString() else "$name ($versionCode)"
}

@Composable
private fun LogoutDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.app_logout_title)) },
        text = { Text(stringResource(R.string.app_logout_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.app_logout_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

private const val APP_TAB_INDEX_METADATA = "app_tab_index"

@Composable
private fun OfflineBanner(
    isChecking: Boolean,
    onRetry: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp)
        ) {
            Icon(Icons.Outlined.CloudOff, contentDescription = null)
            Text(
                text = stringResource(R.string.browse_offline),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f)
            )
            if (isChecking) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.browse_retry))
                }
            }
        }
    }
}

private const val OFFLINE_REDIRECT_DELAY_MS = 3_000L
