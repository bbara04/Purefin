package hu.bbara.purefin.ui.screen.download.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import hu.bbara.purefin.core.feature.downloads.DownloadedContent
import hu.bbara.purefin.core.feature.downloads.DownloadsViewModel
import hu.bbara.purefin.core.model.EpisodeUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.ui.common.card.MediaImageCard
import hu.bbara.purefin.ui.model.MediaAction

@Composable
fun DownloadsContent(
    onBrowse: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val downloads = viewModel.downloads.collectAsStateWithLifecycle(initialValue = DownloadedContent())
    val activeDownloads = viewModel.activeDownloads.collectAsStateWithLifecycle()

    var pendingRemoval by remember { mutableStateOf<MediaUiModel?>(null) }

    val isEmpty = downloads.value.isEmpty && activeDownloads.value.isEmpty()

    if (isEmpty) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .testTag(DownloadsEmptyStateTag),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.Download,
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "No downloads yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Download movies and episodes to watch them offline.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 8.dp)
            )
            if (onBrowse != null) {
                Button(
                    onClick = onBrowse,
                    modifier = Modifier.testTag(DownloadsBrowseButtonTag)
                ) {
                    Text(text = "Browse library")
                }
            }
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 120.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .testTag(DownloadsGridTag)
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (activeDownloads.value.isNotEmpty()) {
            item(key = "downloading-header", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "Downloading",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            items(
                items = activeDownloads.value,
                key = { it.contentId },
                span = { GridItemSpan(maxLineSpan) }
            ) { item ->
                DownloadingItemRow(
                    item = item,
                    onCancel = { viewModel.cancelDownload(it) },
                    modifier = Modifier.testTag("$DownloadsActiveItemTagPrefix${item.contentId}")
                )
            }
            if (!downloads.value.isEmpty) {
                item(key = "downloaded-header", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = "Downloaded",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
        items(downloads.value.movies, key = { item -> item.media.id }) { item ->
            val popupActions = remember(item.media) {
                listOf(MediaAction(name = "Remove download") { pendingRemoval = item.media })
            }

            MediaImageCard(
                imageUrl = item.media.primaryImageUrl,
                title = item.media.primaryText,
                subtitle = item.media.secondaryText,
                onClick = { viewModel.onMovieSelected(item.media.id) },
                popupActions = popupActions,
                modifier = Modifier.testTag("$DownloadsItemTagPrefix${item.media.id}")
            )
        }
        downloads.value.series.forEach { series ->
            item(key = "series-header-${series.seriesId}", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = series.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .clickable { viewModel.onSeriesSelected(series.seriesId) }
                )
            }
            items(
                items = series.episodes,
                key = { it.media.id },
                span = { GridItemSpan(maxLineSpan) }
            ) { episode ->
                DownloadedEpisodeRow(
                    episode = episode,
                    onClick = { viewModel.onEpisodeSelected(episode.media) },
                    onLongClick = { pendingRemoval = episode.media },
                    modifier = Modifier.testTag("$DownloadsItemTagPrefix${episode.media.id}")
                )
            }
        }
    }

    pendingRemoval?.let { media ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(text = "Remove download?") },
            text = { Text(text = "\"${if (media is EpisodeUiModel) media.secondaryText else media.primaryText}\" will be deleted from this device.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeDownload(media)
                        pendingRemoval = null
                    }
                ) {
                    Text(text = "Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) {
                    Text(text = "Cancel")
                }
            }
        )
    }
}

internal const val DownloadsEmptyStateTag = "downloads-empty-state"
internal const val DownloadsBrowseButtonTag = "downloads-browse-button"
internal const val DownloadsGridTag = "downloads-grid"
internal const val DownloadsActiveItemTagPrefix = "downloads-active-item-"
internal const val DownloadsItemTagPrefix = "downloads-item-"
