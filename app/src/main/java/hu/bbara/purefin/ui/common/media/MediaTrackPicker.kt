package hu.bbara.purefin.ui.common.media

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.R
import hu.bbara.purefin.core.data.AudioTrackChoice
import hu.bbara.purefin.core.data.MediaTrackChoices
import hu.bbara.purefin.core.data.MediaTrackSelection
import hu.bbara.purefin.core.data.SubtitleTrackChoice

enum class MediaTrackPickerType { AUDIO, SUBTITLES }

/**
 * Builds the audio/subtitle chips model of a detail screen. The chips are only clickable
 * when [choices] has tracks to pick from.
 */
@Composable
fun rememberMediaDetailPlaybackSettings(
    choices: MediaTrackChoices?,
    selection: MediaTrackSelection,
    onOpenPicker: (MediaTrackPickerType) -> Unit,
): MediaDetailPlaybackSettingsUiModel {
    val defaultLabel = stringResource(R.string.media_track_default)
    val offLabel = stringResource(R.string.media_subtitles_off)
    return MediaDetailPlaybackSettingsUiModel(
        audioTrack = selection.audio?.title ?: defaultLabel,
        subtitles = when {
            choices == null -> defaultLabel
            else -> selection.subtitle?.title ?: offLabel
        },
        onAudioClick = if (choices != null && choices.audio.isNotEmpty()) {
            { onOpenPicker(MediaTrackPickerType.AUDIO) }
        } else {
            null
        },
        onSubtitlesClick = if (choices != null && choices.subtitles.isNotEmpty()) {
            { onOpenPicker(MediaTrackPickerType.SUBTITLES) }
        } else {
            null
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaTrackPickerSheet(
    type: MediaTrackPickerType,
    choices: MediaTrackChoices,
    selection: MediaTrackSelection,
    onSelectAudio: (AudioTrackChoice) -> Unit,
    onSelectSubtitle: (SubtitleTrackChoice?) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            when (type) {
                MediaTrackPickerType.AUDIO -> {
                    PickerTitle(stringResource(R.string.media_audio_label))
                    LazyColumn {
                        items(choices.audio, key = { it.index }) { choice ->
                            PickerOption(
                                label = choice.title,
                                selected = choice == selection.audio,
                                onClick = {
                                    onSelectAudio(choice)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                MediaTrackPickerType.SUBTITLES -> {
                    PickerTitle(stringResource(R.string.media_subtitles_label))
                    LazyColumn {
                        item(key = "off") {
                            PickerOption(
                                label = stringResource(R.string.media_subtitles_off),
                                selected = selection.subtitle == null,
                                onClick = {
                                    onSelectSubtitle(null)
                                    onDismiss()
                                }
                            )
                        }
                        items(choices.subtitles, key = { it.index }) { choice ->
                            PickerOption(
                                label = choice.title,
                                selected = choice == selection.subtitle,
                                onClick = {
                                    onSelectSubtitle(choice)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
    )
}

@Composable
private fun PickerOption(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(label) },
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        modifier = Modifier.selectable(
            selected = selected,
            role = Role.RadioButton,
            onClick = onClick
        )
    )
}
