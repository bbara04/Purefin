package hu.bbara.purefin.ui.screen.download.components

import android.text.format.Formatter
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.downloads.DownloadedEpisode
import hu.bbara.purefin.ui.common.image.PurefinAsyncImage

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun DownloadedEpisodeRow(
    episode: DownloadedEpisode,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier
) {
    SegmentedListItem(
        onClick = onClick,
        onLongClick = onLongClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        modifier = modifier,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        supportingContent = episode.sizeBytes?.let { sizeBytes ->
            { Text(text = Formatter.formatShortFileSize(LocalContext.current, sizeBytes)) }
        },
        leadingContent = {
            PurefinAsyncImage(
                model = episode.media.primaryImageUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(112.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(8.dp))
            )
        },
        trailingContent = if (episode.isSmart) {
            {
                AssistChip(
                    onClick = {},
                    label = { Text(text = stringResource(R.string.downloads_smart_label)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(AssistChipDefaults.IconSize)
                        )
                    }
                )
            }
        } else null
    ) {
        Text(
            text = episode.title,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}
