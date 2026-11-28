package hu.bbara.purefin.ui.screen.account

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.clickable
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.account.AccountSwitcherViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherSheet(
    onDismiss: () -> Unit,
    viewModel: AccountSwitcherViewModel = hiltViewModel(),
) {
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val isSwitching by viewModel.isSwitching.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.seedCurrentAccount()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.account_switcher_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
        )
        LazyColumn {
            items(accounts, key = { it.account.id }) { item ->
                ListItem(
                    leadingContent = {
                        Icon(imageVector = Icons.Outlined.Person, contentDescription = null)
                    },
                    headlineContent = { Text(item.account.userName) },
                    supportingContent = { Text(item.account.serverName ?: item.account.serverUrl) },
                    trailingContent = {
                        if (item.isCurrent) {
                            Icon(
                                imageVector = Icons.Outlined.Check,
                                contentDescription = stringResource(R.string.account_switcher_current)
                            )
                        }
                    },
                    modifier = Modifier.clickable(enabled = !isSwitching) {
                        if (item.isCurrent) {
                            onDismiss()
                        } else {
                            viewModel.switchTo(item.account, onDone = onDismiss)
                        }
                    }
                )
            }
            item {
                ListItem(
                    leadingContent = {
                        if (isSwitching) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                        } else {
                            Icon(imageVector = Icons.Outlined.Add, contentDescription = null)
                        }
                    },
                    headlineContent = { Text(stringResource(R.string.account_switcher_add)) },
                    modifier = Modifier.clickable(enabled = !isSwitching) {
                        onDismiss()
                        viewModel.addAccount()
                    }
                )
            }
        }
    }
}
