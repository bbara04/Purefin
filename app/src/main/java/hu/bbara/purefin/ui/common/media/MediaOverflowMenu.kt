package hu.bbara.purefin.ui.common.media

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R
import hu.bbara.purefin.core.download.DownloadState
import hu.bbara.purefin.ui.common.button.GhostIconButton
import hu.bbara.purefin.core.ui.R as CoreUiR

data class MediaOverflowMenuItem(
    val text: String,
    val icon: ImageVector,
    val onClick: () -> Unit,
)

@Composable
fun MediaOverflowMenu(items: List<MediaOverflowMenuItem>) {
    var expanded by remember { mutableStateOf(false) }

    // The Box is the anchor of the menu.
    Box {
        GhostIconButton(
            icon = Icons.Outlined.MoreVert,
            contentDescription = stringResource(R.string.common_more),
            onClick = { expanded = true }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.text) },
                    leadingIcon = { Icon(imageVector = item.icon, contentDescription = null) },
                    onClick = {
                        expanded = false
                        item.onClick()
                    }
                )
            }
        }
    }
}

/** Menu entry doing the same as the download button in the given state. */
@Composable
fun downloadOverflowMenuItem(
    downloadState: DownloadState,
    onClick: () -> Unit,
): MediaOverflowMenuItem {
    val (textRes, icon) = when (downloadState) {
        is DownloadState.NotDownloaded -> CoreUiR.string.details_download to Icons.Outlined.Download
        is DownloadState.Downloading -> CoreUiR.string.details_cancel_download to Icons.Outlined.Close
        is DownloadState.Downloaded -> CoreUiR.string.details_remove_download to Icons.Outlined.Delete
        is DownloadState.Failed -> CoreUiR.string.details_retry_download to Icons.Outlined.Download
    }
    return MediaOverflowMenuItem(text = stringResource(textRes), icon = icon, onClick = onClick)
}

@Composable
fun RefreshFailureSnackbar(
    refreshFailed: Boolean,
    snackbarHostState: SnackbarHostState,
    onShown: () -> Unit,
) {
    val message = stringResource(R.string.details_refresh_failed)
    LaunchedEffect(refreshFailed) {
        if (refreshFailed) {
            snackbarHostState.showSnackbar(message)
            onShown()
        }
    }
}
