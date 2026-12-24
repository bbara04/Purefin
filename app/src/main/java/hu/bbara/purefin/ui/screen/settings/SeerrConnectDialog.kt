package hu.bbara.purefin.ui.screen.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.settings.SeerrConnectViewModel
import hu.bbara.purefin.ui.common.seerr.seerrErrorMessage

@Composable
fun SeerrConnectDialog(
    onDismiss: () -> Unit,
    onConnected: () -> Unit,
    onDisconnected: () -> Unit,
    viewModel: SeerrConnectViewModel = hiltViewModel()
) {
    val connectedServerUrl by viewModel.connectedServerUrl.collectAsStateWithLifecycle()
    val url by viewModel.url.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val errorMessage = (result as? SeerrConnectViewModel.Result.Error)?.let { seerrErrorMessage(it.error) }
    val serverUrl = connectedServerUrl

    LaunchedEffect(result) {
        when (result) {
            SeerrConnectViewModel.Result.Success -> onConnected()
            SeerrConnectViewModel.Result.Disconnected -> onDisconnected()
            else -> Unit
        }
    }

    DisposableEffect(viewModel) {
        onDispose { viewModel.reset() }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text(text = stringResource(R.string.seerr_title)) },
        text = {
            Column {
                if (serverUrl == null) {
                    OutlinedTextField(
                        value = url,
                        onValueChange = viewModel::onUrlChange,
                        label = { Text(text = stringResource(R.string.seerr_server_address_label)) },
                        placeholder = { Text(text = stringResource(R.string.seerr_server_address_placeholder)) },
                        singleLine = true,
                        enabled = !isSubmitting,
                        isError = errorMessage != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { viewModel.connect() })
                    )
                    Text(
                        text = stringResource(R.string.seerr_sign_in_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                } else {
                    Text(text = stringResource(R.string.seerr_connected_to, serverUrl))
                }
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.padding(top = 16.dp))
                }
                errorMessage?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            if (serverUrl == null) {
                TextButton(
                    onClick = viewModel::connect,
                    enabled = url.isNotBlank() && !isSubmitting
                ) {
                    Text(text = stringResource(R.string.seerr_connect))
                }
            } else {
                TextButton(onClick = viewModel::disconnect, enabled = !isSubmitting) {
                    Text(text = stringResource(R.string.seerr_disconnect))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(
                    text = stringResource(
                        if (serverUrl == null) R.string.common_cancel else R.string.seerr_close
                    )
                )
            }
        }
    )
}
