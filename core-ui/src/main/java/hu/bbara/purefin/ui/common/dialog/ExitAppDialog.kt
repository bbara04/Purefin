package hu.bbara.purefin.ui.common.dialog

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.core.ui.R

@Composable
fun ExitAppDialog(
    onCloseConfirmed: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_exit_title)) },
        text = { Text(stringResource(R.string.settings_exit_message)) },
        confirmButton = {
            TextButton(onClick = onCloseConfirmed) {
                Text(stringResource(R.string.settings_exit_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.settings_exit_cancel))
            }
        }
    )
}
