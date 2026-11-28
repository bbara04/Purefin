package hu.bbara.purefin.ui.screen.cast

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.VolumeDown
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import hu.bbara.purefin.R
import hu.bbara.purefin.cast.CastConnectionState
import hu.bbara.purefin.cast.CastViewModel
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.navigation.LocalNavigationManager

/** Bottom sheet shown while connected: now playing, receiver volume and the disconnect actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastConnectedSheet(
    onDismiss: () -> Unit,
    viewModel: CastViewModel = hiltViewModel(),
) {
    val castManager = viewModel.castManager
    val navigationManager = LocalNavigationManager.current
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    val state by castManager.castState.collectAsStateWithLifecycle()
    val volume by viewModel.volume.collectAsStateWithLifecycle()

    LaunchedEffect(connectionState) {
        if (connectionState !is CastConnectionState.Connected) onDismiss()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        ListItem(
            leadingContent = {
                Icon(
                    imageVector = Icons.Outlined.CastConnected,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            },
            headlineContent = {
                Text(
                    text = (connectionState as? CastConnectionState.Connected)?.deviceName.orEmpty(),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            supportingContent = { Text(stringResource(R.string.cast_connected)) },
        )
        if (state.mediaId != null) {
            ListItem(
                leadingContent = {
                    AsyncImage(
                        model = state.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                },
                headlineContent = { Text(state.title.orEmpty(), maxLines = 1) },
                supportingContent = state.subtitle?.let { { Text(it, maxLines = 1) } },
                trailingContent = {
                    FilledTonalIconButton(
                        onClick = { if (state.isPlaying) castManager.pause() else castManager.play() },
                    ) {
                        Icon(
                            imageVector = if (state.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                            contentDescription = stringResource(
                                if (state.isPlaying) R.string.cast_pause else R.string.cast_play
                            ),
                        )
                    }
                },
                modifier = Modifier.clickable {
                    onDismiss()
                    navigationManager.navigate(Route.CastControlsRoute)
                },
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 8.dp),
        ) {
            Icon(Icons.Outlined.VolumeDown, contentDescription = stringResource(R.string.cast_volume_down))
            Slider(
                value = volume,
                onValueChange = viewModel::setVolume,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Outlined.VolumeUp, contentDescription = stringResource(R.string.cast_volume_up))
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 24.dp),
        ) {
            FilledTonalButton(
                onClick = { viewModel.disconnect(true) },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.cast_stop))
            }
            OutlinedButton(
                onClick = { viewModel.disconnect(false) },
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.cast_disconnect))
            }
        }
    }
}
