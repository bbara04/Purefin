package hu.bbara.purefin.ui.screen.libraries.components

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R
import hu.bbara.purefin.ui.common.CastButton
import hu.bbara.purefin.ui.screen.home.components.DefaultTopBar
import hu.bbara.purefin.ui.screen.home.components.DefaultTopBarSearchButton
import hu.bbara.purefin.ui.screen.home.components.ProfileMenuButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibrariesTopBar(
    onSearchClick: () -> Unit,
    onCheckForUpdates: () -> Unit,
    isCheckingForUpdates: Boolean,
    onSettingsClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onSwitchAccountClick: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    DefaultTopBar(
        title = stringResource(R.string.main_nav_libraries),
        scrollBehavior = scrollBehavior,
        rightActions = {
            CastButton()
            DefaultTopBarSearchButton(onClick = onSearchClick)
            ProfileMenuButton(
                onCheckForUpdates = onCheckForUpdates,
                isCheckingForUpdates = isCheckingForUpdates,
                onSettingsClick = onSettingsClick,
                onLogoutClick = onLogoutClick,
                onSwitchAccountClick = onSwitchAccountClick
            )
        }
    )
}
