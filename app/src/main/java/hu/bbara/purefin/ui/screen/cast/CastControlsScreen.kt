package hu.bbara.purefin.ui.screen.cast

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Forward30
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import hu.bbara.purefin.R
import hu.bbara.purefin.cast.CastViewModel
import hu.bbara.purefin.navigation.LocalNavigationManager

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CastControlsScreen(
    modifier: Modifier = Modifier,
    viewModel: CastViewModel = hiltViewModel(),
) {
    val castManager = viewModel.castManager
    val navigationManager = LocalNavigationManager.current
    val state by castManager.castState.collectAsStateWithLifecycle()
    val isConnected by castManager.isConnected.collectAsStateWithLifecycle()
    val deviceName by castManager.deviceName.collectAsStateWithLifecycle()
    var showSubtitleSheet by remember { mutableStateOf(false) }
    var seekPosition by remember { mutableStateOf<Float?>(null) }

    // Leave the screen once the session is over.
    LaunchedEffect(isConnected) {
        if (!isConnected) navigationManager.pop()
    }
    BackHandler { navigationManager.pop() }

    val scheme = MaterialTheme.colorScheme
    val durationMs = state.durationMs.coerceAtLeast(0L)
    val shownPositionMs = seekPosition?.toLong() ?: state.positionMs.coerceIn(0L, durationMs.coerceAtLeast(state.positionMs))

    Column(
        modifier = modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { navigationManager.pop() }) {
                Icon(Icons.Outlined.ArrowBack, contentDescription = stringResource(R.string.common_back))
            }
            Text(
                text = deviceName?.let { stringResource(R.string.cast_casting_to, it) }
                    ?: stringResource(R.string.cast_casting_to_device),
                style = MaterialTheme.typography.titleMedium,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.subtitleTracks.isNotEmpty()) {
                IconButton(onClick = { showSubtitleSheet = true }) {
                    Icon(Icons.Outlined.Subtitles, contentDescription = stringResource(R.string.player_subtitles))
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        AsyncImage(
            model = state.imageUrl,
            contentDescription = state.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .weight(1f, fill = false)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp)),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = state.title.orEmpty(),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        state.subtitle?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        Spacer(Modifier.height(24.dp))
        Slider(
            value = shownPositionMs.toFloat(),
            onValueChange = { seekPosition = it },
            onValueChangeFinished = {
                seekPosition?.let { castManager.seekTo(it.toLong()) }
                seekPosition = null
            },
            valueRange = 0f..durationMs.coerceAtLeast(1L).toFloat(),
            enabled = durationMs > 0L,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(formatCastTime(shownPositionMs), style = MaterialTheme.typography.bodySmall)
            Text(
                "-" + formatCastTime((durationMs - shownPositionMs).coerceAtLeast(0L)),
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(24.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { castManager.seekBy(-10_000L) }, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Outlined.Replay10,
                    contentDescription = stringResource(R.string.cast_rewind),
                    modifier = Modifier.size(36.dp),
                )
            }
            FilledIconButton(
                onClick = { if (state.isPlaying) castManager.pause() else castManager.play() },
                modifier = Modifier.size(72.dp),
            ) {
                if (state.isBuffering) {
                    LoadingIndicator(modifier = Modifier.size(40.dp))
                } else {
                    Icon(
                        if (state.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(
                            if (state.isPlaying) R.string.cast_pause else R.string.cast_play
                        ),
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
            IconButton(onClick = { castManager.seekBy(30_000L) }, modifier = Modifier.size(56.dp)) {
                Icon(
                    Icons.Outlined.Forward30,
                    contentDescription = stringResource(R.string.cast_forward),
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        OutlinedButton(
            onClick = {
                castManager.stopCasting()
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
        ) {
            Text(stringResource(R.string.cast_stop))
        }
    }

    if (showSubtitleSheet) {
        ModalBottomSheet(onDismissRequest = { showSubtitleSheet = false }) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                SubtitleOption(
                    label = stringResource(R.string.cast_subtitles_off),
                    selected = state.activeSubtitleTrackId == null,
                    onClick = {
                        castManager.selectSubtitle(null)
                        showSubtitleSheet = false
                    },
                )
                state.subtitleTracks.forEach { track ->
                    SubtitleOption(
                        label = track.label,
                        selected = state.activeSubtitleTrackId == track.id,
                        onClick = {
                            castManager.selectSubtitle(track.id)
                            showSubtitleSheet = false
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun SubtitleOption(label: String, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(label) },
        trailingContent = {
            if (selected) Icon(Icons.Outlined.Check, contentDescription = null)
        },
        modifier = Modifier.clickableItem(onClick),
    )
}

private fun Modifier.clickableItem(onClick: () -> Unit): Modifier =
    this.then(Modifier.clickable(onClick = onClick))

internal fun formatCastTime(positionMs: Long): String {
    val totalSeconds = positionMs / 1000
    val seconds = (totalSeconds % 60).toInt()
    val minutes = ((totalSeconds / 60) % 60).toInt()
    val hours = (totalSeconds / 3600).toInt()
    return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds)
    else "%02d:%02d".format(minutes, seconds)
}
