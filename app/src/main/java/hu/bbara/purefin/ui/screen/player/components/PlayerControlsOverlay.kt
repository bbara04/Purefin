package hu.bbara.purefin.ui.screen.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.Forward30
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.Replay10
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.R
import hu.bbara.purefin.core.player.model.PlayerUiState
import hu.bbara.purefin.core.player.model.TrackOption
import hu.bbara.purefin.model.SegmentType
import hu.bbara.purefin.ui.common.button.GhostIconButton
import hu.bbara.purefin.ui.common.button.PurefinIconButton

@Composable
fun PlayerControlsOverlay(
    uiState: PlayerUiState,
    overlayController: PersistentOverlayController,
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onSeekRelative: (Long) -> Unit,
    onSeekLiveEdge: () -> Unit,
    onSkipSegment: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSelectTrack: (TrackOption) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier,
) {

    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(PlayerControlsOverlayTag)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.Black.copy(alpha = 0.45f),
                        Color.Transparent,
                        Color.Black.copy(alpha = 0.6f)
                    )
                )
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            TopBar(
                title = uiState.title ?: stringResource(R.string.player_title_fallback),
                subtitle = uiState.subtitle,
                onBack = onBack,
                onCast = { },
                onMore = { },
                onOpenQueue = onOpenQueue,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            BottomSection(
                uiState = uiState,
                overlayController = overlayController,
                onScrub = onSeek,
                onNext = onNext,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onSeekForward = { onSeekRelative(30_000) },
                onSeekBackward = { onSeekRelative(-10_000) },
                onSeekLiveEdge = onSeekLiveEdge,
                onSkipSegment = onSkipSegment,
                onSelectTrack = onSelectTrack,
                onSelectSpeed = onSelectSpeed,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

@Composable
private fun TopBar(
    title: String,
    subtitle: String?,
    onBack: () -> Unit,
    onCast: () -> Unit,
    onMore: () -> Unit,
    onOpenQueue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GhostIconButton(
                pressShapes = true,
                icon = Icons.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.common_back),
                onClick = onBack
            )
            Column {
                Text(text = title, color = scheme.onBackground, fontWeight = FontWeight.Bold)
                if (subtitle != null) {
                    Text(text = subtitle, color = scheme.onBackground.copy(alpha = 0.7f), style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GhostIconButton(
                pressShapes = true,
                icon = Icons.Outlined.PlaylistPlay,
                contentDescription = stringResource(R.string.player_queue),
                modifier = Modifier.testTag(PlayerQueueButtonTag),
                onClick = onOpenQueue
            )
            GhostIconButton(icon = Icons.Outlined.Cast, contentDescription = stringResource(R.string.common_cast), onClick = onCast, pressShapes = true)
            GhostIconButton(icon = Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.common_more), onClick = onMore, pressShapes = true)
        }
    }
}

@Composable
private fun BottomSection(
    uiState: PlayerUiState,
    overlayController: PersistentOverlayController,
    onScrub: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekForward: () -> Unit,
    onSeekBackward: () -> Unit,
    onSeekLiveEdge: () -> Unit,
    onSkipSegment: () -> Unit,
    onSelectTrack: (TrackOption) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        PlayerTimeRow(
            positionMs = uiState.positionMs,
            durationMs = uiState.durationMs,
            isLive = uiState.isLive,
            onSeekLiveEdge = onSeekLiveEdge,
            modifier = Modifier.padding(horizontal = 8.dp)
        )
        PlayerSeekBar(
            positionMs = uiState.positionMs,
            durationMs = uiState.durationMs,
            bufferedMs = uiState.bufferedMs,
            chapterMarkers = uiState.chapters,
            adMarkers = uiState.ads,
            onSeek = onScrub,
            modifier = Modifier.testTag(PlayerSeekBarTag)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
        ) {
            Row(
                modifier = Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PurefinIconButton(
                    pressShapes = true,
                    icon = Icons.Outlined.SkipPrevious,
                    contentDescription = stringResource(R.string.player_previous),
                    onClick = onPrevious,
                    modifier = Modifier.testTag(PlayerPreviousButtonTag),
                    size = 64
                )
                PurefinIconButton(
                    pressShapes = true,
                    icon = Icons.Outlined.Replay10,
                    contentDescription = stringResource(R.string.player_seek_backward),
                    onClick = onSeekBackward,
                    modifier = Modifier.testTag(PlayerSeekBackwardButtonTag),
                    size = 64
                )
                PurefinIconButton(
                    pressShapes = true,
                    icon = if (uiState.isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                    contentDescription = stringResource(R.string.player_play_pause),
                    onClick = onPlayPause,
                    modifier = Modifier.testTag(PlayerPlayPauseButtonTag),
                    size = 80
                )
                PurefinIconButton(
                    pressShapes = true,
                    icon = Icons.Outlined.Forward30,
                    contentDescription = stringResource(R.string.player_seek_forward),
                    onClick = onSeekForward,
                    modifier = Modifier.testTag(PlayerSeekForwardButtonTag),
                    size = 64
                )
                PurefinIconButton(
                    pressShapes = true,
                    icon = Icons.Outlined.SkipNext,
                    contentDescription = stringResource(R.string.player_next),
                    onClick = onNext,
                    modifier = Modifier.testTag(PlayerNextButtonTag),
                    size = 64
                )
            }
            Row(
                modifier = Modifier.align(Alignment.CenterStart),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QualitySelectionButton(
                    options = uiState.qualityTracks,
                    selectedId = uiState.selectedQualityTrackId,
                    onSelect = onSelectTrack,
                    overlayController = overlayController
                )
                AudioSelectionButton(
                    options = uiState.audioTracks,
                    selectedId = uiState.selectedAudioTrackId,
                    onSelect = onSelectTrack,
                    overlayController = overlayController
                )
                SubtitlesSelectionButton(
                    options = uiState.textTracks,
                    selectedId = uiState.selectedTextTrackId,
                    onSelect = onSelectTrack,
                    overlayController = overlayController
                )
                SpeedSelectionButton(
                    selectedSpeed = uiState.playbackSpeed,
                    onSelect = onSelectSpeed,
                    overlayController = overlayController
                )
            }
            if (uiState.activeSkippableSegmentEndMs != null) {
                SkipSegmentButton(
                    onClick = onSkipSegment,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .testTag(PlayerSkipSegmentButtonTag),
                    segmentType = uiState.activeSkippableSegmentType
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

internal const val PlayerControlsOverlayTag = "player-controls-overlay"
internal const val PlayerQueueButtonTag = "player_queue_button"
internal const val PlayerSeekBarTag = "player_seek_bar"
internal const val PlayerPreviousButtonTag = "player_previous_button"
internal const val PlayerSeekBackwardButtonTag = "player_seek_backward_button"
internal const val PlayerPlayPauseButtonTag = "player_play_pause_button"
internal const val PlayerSeekForwardButtonTag = "player_seek_forward_button"
internal const val PlayerNextButtonTag = "player_next_button"
internal const val PlayerSkipSegmentButtonTag = "player_skip_segment_button"

@Composable
fun SkipSegmentButton(
    onClick: () -> Unit,
    segmentType: SegmentType?,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
        modifier = modifier
    ) {
        Icon(
            imageVector = Icons.Outlined.SkipNext,
            contentDescription = null,
            modifier = Modifier.size(ButtonDefaults.IconSize)
        )
        Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
        Text(text = if (segmentType == SegmentType.OUTRO) stringResource(R.string.player_skip_credits) else stringResource(R.string.player_skip_intro))
    }
}

@Composable
internal fun PlayerTimeRow(
    positionMs: Long,
    durationMs: Long,
    isLive: Boolean,
    onSeekLiveEdge: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = formatTime(positionMs),
            color = scheme.onSurface,
            style = MaterialTheme.typography.bodySmall
        )
        if (isLive) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = stringResource(R.string.player_live), color = scheme.primary, fontWeight = FontWeight.Bold)
                if (onSeekLiveEdge != null) {
                    Text(
                        text = stringResource(R.string.player_catch_up),
                        color = scheme.onSurface,
                        modifier = Modifier.clickable { onSeekLiveEdge() }
                    )
                }
            }
        } else {
            Text(
                text = formatTime(durationMs),
                color = scheme.onSurface,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

private fun formatTime(positionMs: Long): String {
    val totalSeconds = positionMs / 1000
    val seconds = (totalSeconds % 60).toInt()
    val minutes = ((totalSeconds / 60) % 60).toInt()
    val hours = (totalSeconds / 3600).toInt()
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
