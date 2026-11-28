package hu.bbara.purefin.ui.screen.player.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.R
import hu.bbara.purefin.ui.common.button.PurefinIconButton
import hu.bbara.purefin.core.player.model.TrackOption

@Composable
fun QualitySelectionButton(
    options: List<TrackOption>,
    selectedId: String?,
    onSelect: (TrackOption) -> Unit,
    overlayController: PersistentOverlayController,
    modifier: Modifier = Modifier
) {
    PurefinIconButton(
        pressShapes = true,
        icon = Icons.Outlined.HighQuality,
        contentDescription = stringResource(R.string.player_quality),
        onClick = {
            overlayController.show {
                TrackSelectionPanel(
                    title = stringResource(R.string.player_quality),
                    options = options,
                    selectedId = selectedId,
                    onClose = { overlayController.hide() },
                    onSelect = { option ->
                        onSelect(option)
                        overlayController.hide()
                    }
                )
            }
        },
        modifier = modifier.testTag(PlayerQualityButtonTag)
    )
}

@Composable
fun AudioSelectionButton(
    options: List<TrackOption>,
    selectedId: String?,
    onSelect: (TrackOption) -> Unit,
    overlayController: PersistentOverlayController,
    modifier: Modifier = Modifier
) {
    PurefinIconButton(
        pressShapes = true,
        icon = Icons.Outlined.Language,
        contentDescription = stringResource(R.string.player_audio),
        onClick = {
            overlayController.show {
                TrackSelectionPanel(
                    title = stringResource(R.string.player_audio),
                    options = options,
                    selectedId = selectedId,
                    onClose = { overlayController.hide() },
                    onSelect = { option ->
                        onSelect(option)
                        overlayController.hide()
                    }
                )
            }
        },
        modifier = modifier.testTag(PlayerAudioButtonTag)
    )
}

@Composable
fun SubtitlesSelectionButton(
    options: List<TrackOption>,
    selectedId: String?,
    onSelect: (TrackOption) -> Unit,
    overlayController: PersistentOverlayController,
    modifier: Modifier = Modifier
) {
    PurefinIconButton(
        pressShapes = true,
        icon = Icons.Outlined.ClosedCaption,
        contentDescription = stringResource(R.string.player_subtitles),
        onClick = {
            overlayController.show {
                TrackSelectionPanel(
                    title = stringResource(R.string.player_subtitles),
                    options = options,
                    selectedId = selectedId,
                    onClose = { overlayController.hide() },
                    onSelect = { option ->
                        onSelect(option)
                        overlayController.hide()
                    }
                )
            }
        },
        modifier = modifier.testTag(PlayerSubtitlesButtonTag)
    )
}

private val PlaybackSpeeds = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

@Composable
fun SpeedSelectionButton(
    selectedSpeed: Float,
    onSelect: (Float) -> Unit,
    overlayController: PersistentOverlayController,
    modifier: Modifier = Modifier
) {
    val normalSpeedLabel = stringResource(R.string.player_speed_normal)
    PurefinIconButton(
        pressShapes = true,
        icon = Icons.Outlined.Speed,
        contentDescription = stringResource(R.string.player_playback_speed),
        onClick = {
            overlayController.show {
                SelectionPanel(
                    title = stringResource(R.string.player_playback_speed),
                    labels = PlaybackSpeeds.map { formatPlaybackSpeed(it, normalSpeedLabel) },
                    selectedIndex = PlaybackSpeeds.indexOf(selectedSpeed),
                    onClose = { overlayController.hide() },
                    onSelect = { index ->
                        onSelect(PlaybackSpeeds[index])
                        overlayController.hide()
                    }
                )
            }
        },
        modifier = modifier.testTag(PlayerSpeedButtonTag)
    )
}

private fun formatPlaybackSpeed(speed: Float, normalSpeedLabel: String): String =
    if (speed == 1f) normalSpeedLabel else "${speed.toString().removeSuffix(".0")}x"

@Composable
private fun TrackSelectionPanel(
    title: String,
    options: List<TrackOption>,
    selectedId: String?,
    onSelect: (TrackOption) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    SelectionPanel(
        title = title,
        labels = options.map { it.label },
        selectedIndex = options.indexOfFirst { it.id == selectedId },
        onSelect = { index -> onSelect(options[index]) },
        onClose = onClose,
        modifier = modifier
    )
}

@Composable
private fun SelectionPanel(
    title: String,
    labels: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag(PlayerTrackPanelTag)
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        Surface(
            modifier = Modifier
                .sizeIn(
                    minWidth = 280.dp,
                    maxWidth = 280.dp,
                    minHeight = 220.dp,
                    maxHeight = 360.dp
                )
                .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp, bottomStart = 24.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { /* Consume taps inside the panel so outside taps dismiss the overlay. */ }
                ),
            color = scheme.surface.copy(alpha = 0.97f)
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 12.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 8.dp, end = 4.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onClose)
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.player_close_sheet, title),
                            tint = scheme.onSurface
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 292.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    labels.forEachIndexed { index, label ->
                        val selected = index == selectedIndex
                        TrackOptionItem(
                            label = label,
                            selected = selected,
                            onClick = { onSelect(index) },
                            modifier = Modifier.testTag(
                                when {
                                    selected -> PlayerTrackSelectedItemTag
                                    index == 0 -> PlayerTrackFirstItemTag
                                    index == labels.lastIndex -> PlayerTrackLastItemTag
                                    else -> "$PlayerTrackItemTagPrefix$index"
                                }
                            )
                        )
                    }
                }
            }
        }
    }
}

internal const val PlayerQualityButtonTag = "player_quality_button"
internal const val PlayerAudioButtonTag = "player_audio_button"
internal const val PlayerSubtitlesButtonTag = "player_subtitles_button"
internal const val PlayerSpeedButtonTag = "player_speed_button"
internal const val PlayerTrackPanelTag = "player_track_panel"
internal const val PlayerTrackSelectedItemTag = "player_track_selected_item"
internal const val PlayerTrackFirstItemTag = "player_track_first_item"
internal const val PlayerTrackLastItemTag = "player_track_last_item"
internal const val PlayerTrackItemTagPrefix = "player_track_item_"

@Composable
private fun TrackOptionItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) {
                    scheme.primary.copy(alpha = 0.15f)
                } else {
                    scheme.surfaceVariant.copy(alpha = 0.6f)
                }
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = label,
            color = scheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
