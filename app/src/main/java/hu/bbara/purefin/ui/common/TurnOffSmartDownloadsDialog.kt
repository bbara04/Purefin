package hu.bbara.purefin.ui.common

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R

@Composable
fun TurnOffSmartDownloadsDialog(
    onKeepEpisodes: () -> Unit,
    onDeleteEpisodes: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.smart_downloads_turn_off_title)) },
        text = { Text(stringResource(R.string.smart_downloads_turn_off_message)) },
        confirmButton = {
            Column {
                TextButton(onClick = onKeepEpisodes) {
                    Text(stringResource(R.string.smart_downloads_keep_episodes))
                }
                TextButton(onClick = onDeleteEpisodes) {
                    Text(stringResource(R.string.smart_downloads_delete_episodes))
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        }
    )
}
