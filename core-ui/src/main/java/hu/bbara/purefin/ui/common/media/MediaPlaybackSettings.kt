package hu.bbara.purefin.ui.common.media

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.bbara.purefin.core.ui.R

@Composable
fun MediaPlaybackSettings(
    backgroundColor: Color,
    foregroundColor: Color,
    audioTrack: String,
    subtitles: String,
    onAudioClick: (() -> Unit)? = null,
    onSubtitlesClick: (() -> Unit)? = null,
    audioIcon: ImageVector = Icons.Outlined.VolumeUp,
    subtitleIcon: ImageVector = Icons.Outlined.ClosedCaption,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        MediaSettingDropdown(
            backgroundColor = backgroundColor,
            foregroundColor = foregroundColor,
            label = stringResource(R.string.details_audio_track),
            value = audioTrack,
            icon = audioIcon,
            onClick = onAudioClick
        )
        MediaSettingDropdown(
            backgroundColor = backgroundColor,
            foregroundColor = foregroundColor,
            label = stringResource(R.string.details_subtitles),
            value = subtitles,
            icon = subtitleIcon,
            onClick = onSubtitlesClick
        )
    }
}

@Composable
private fun MediaSettingDropdown(
    backgroundColor: Color,
    foregroundColor: Color,
    label: String,
    value: String,
    icon: ImageVector,
    onClick: (() -> Unit)?
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(12.dp)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = label,
            color = foregroundColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Row(
            modifier = Modifier
                .height(38.dp)
                .onFocusChanged { isFocused = it.isFocused }
                .border(
                    width = if (isFocused) 3.dp else 0.dp,
                    color = foregroundColor,
                    shape = shape
                )
                .clip(shape)
                .background(backgroundColor)
                .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(text = value, color = foregroundColor, fontSize = 14.sp)
            }
            Icon(
                imageVector = Icons.Outlined.ExpandMore,
                contentDescription = null,
                tint = foregroundColor
            )
        }
    }
}
