package hu.bbara.purefin.ui.screen.home.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.account.AccountSwitcherViewModel

/** Profile icon button with the account menu, shared by the tabs' top bars. */
@Composable
fun ProfileMenuButton(
    onCheckForUpdates: () -> Unit,
    isCheckingForUpdates: Boolean,
    onSettingsClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onSwitchAccountClick: () -> Unit,
    viewModel: AccountSwitcherViewModel = hiltViewModel(),
) {
    var isExpanded by remember { mutableStateOf(false) }
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val currentAccount = accounts.firstOrNull { it.isCurrent }?.account

    fun select(action: () -> Unit) {
        isExpanded = false
        action()
    }

    // The Box anchors the menu to its button.
    Box {
        DefaultTopBarIconButton(
            imageVector = Icons.Outlined.Person,
            contentDescription = stringResource(R.string.home_profile),
            onClick = {
                viewModel.seedCurrentAccount()
                isExpanded = true
            },
        )
        DropdownMenu(
            expanded = isExpanded,
            onDismissRequest = { isExpanded = false },
        ) {
            if (currentAccount != null) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Text(
                        text = currentAccount.userName,
                        style = MaterialTheme.typography.titleSmall
                    )
                    currentAccount.serverUrl.toUri().host?.let { host ->
                        Text(
                            text = host,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider()
            }
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_menu_switch_account)) },
                onClick = { select(onSwitchAccountClick) }
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.home_menu_settings)) },
                onClick = { select(onSettingsClick) }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(
                            if (isCheckingForUpdates) R.string.home_menu_checking_updates else R.string.home_menu_check_updates
                        )
                    )
                },
                enabled = !isCheckingForUpdates,
                onClick = { select(onCheckForUpdates) }
            )
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.browse_log_out)) },
                colors = MenuDefaults.itemColors(textColor = MaterialTheme.colorScheme.error),
                onClick = { select(onLogoutClick) }
            )
        }
    }
}
