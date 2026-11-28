package hu.bbara.purefin.ui.screen.home.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R
import hu.bbara.purefin.ui.common.CastButton

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeTopBar(
    onSearchClick: () -> Unit,
    onCheckForUpdates: () -> Unit,
    isCheckingForUpdates: Boolean,
    onSettingsClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onSwitchAccountClick: () -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    var isProfileMenuExpanded by remember { mutableStateOf(false) }

    DefaultTopBar(
        scrollBehavior = scrollBehavior,
        rightActions = {
            CastButton()
            DefaultTopBarSearchButton(onClick = onSearchClick)
            DefaultTopBarIconButton(
                imageVector = Icons.Outlined.Person,
                contentDescription = stringResource(R.string.home_profile),
                onClick = { isProfileMenuExpanded = true },
            )
            DropdownMenu(
                expanded = isProfileMenuExpanded,
                onDismissRequest = { isProfileMenuExpanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(if (isCheckingForUpdates) stringResource(R.string.home_menu_checking_updates) else stringResource(R.string.home_menu_check_updates)) },
                    enabled = !isCheckingForUpdates,
                    onClick = {
                        isProfileMenuExpanded = false
                        onCheckForUpdates()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_menu_settings)) },
                    onClick = {
                        isProfileMenuExpanded = false
                        onSettingsClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_menu_switch_account)) },
                    onClick = {
                        isProfileMenuExpanded = false
                        onSwitchAccountClick()
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.home_menu_logout)) },
                    onClick = {
                        isProfileMenuExpanded = false
                        onLogoutClick()
                    }
                )
            }
        }
    )
}
