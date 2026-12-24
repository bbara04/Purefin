package hu.bbara.purefin.ui.screen.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.settings.QuickConnectAuthorizeViewModel
import hu.bbara.purefin.ui.common.text.asString

@Composable
fun QuickConnectAuthorizeDialog(
    onDismiss: () -> Unit,
    onAuthorized: () -> Unit,
    viewModel: QuickConnectAuthorizeViewModel = hiltViewModel()
) {
    val code by viewModel.code.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val errorMessage = (result as? QuickConnectAuthorizeViewModel.Result.Error)?.message?.asString()

    LaunchedEffect(result) {
        if (result is QuickConnectAuthorizeViewModel.Result.Success) {
            onAuthorized()
        }
    }

    DisposableEffect(viewModel) {
        onDispose { viewModel.reset() }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text(text = stringResource(R.string.settings_quick_connect_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = code,
                    onValueChange = viewModel::onCodeChange,
                    label = { Text(text = stringResource(R.string.settings_quick_connect_code_label)) },
                    singleLine = true,
                    enabled = !isSubmitting,
                    isError = errorMessage != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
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
            TextButton(
                onClick = viewModel::authorize,
                enabled = code.isNotBlank() && !isSubmitting
            ) {
                Text(text = stringResource(R.string.settings_quick_connect_authorize))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text(text = stringResource(R.string.common_cancel))
            }
        }
    )
}
