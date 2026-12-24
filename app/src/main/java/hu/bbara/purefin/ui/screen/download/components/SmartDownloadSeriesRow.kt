package hu.bbara.purefin.ui.screen.download.components

import android.text.format.Formatter
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import hu.bbara.purefin.R
import hu.bbara.purefin.core.download.SmartDownloadSeriesInfo

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun SmartDownloadSeriesRow(
    info: SmartDownloadSeriesInfo,
    onClick: () -> Unit,
    onTurnOff: () -> Unit,
    index: Int,
    count: Int,
    modifier: Modifier = Modifier
) {
    val title = info.seriesName ?: stringResource(R.string.downloads_section_smart)

    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index = index, count = count),
        modifier = modifier,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        leadingContent = {
            Icon(imageVector = Icons.Outlined.AutoAwesome, contentDescription = null)
        },
        supportingContent = {
            Text(
                text = pluralStringResource(
                    R.plurals.downloads_smart_series_summary,
                    info.count,
                    info.count,
                    info.episodesOnDevice,
                    Formatter.formatShortFileSize(LocalContext.current, info.bytesOnDisk)
                )
            )
        },
        trailingContent = {
            IconButton(onClick = onTurnOff) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.browse_turn_off_smart_of, title)
                )
            }
        }
    ) {
        Text(
            text = title,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
