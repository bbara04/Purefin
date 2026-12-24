package hu.bbara.purefin.ui.screen.download.components

import android.text.format.Formatter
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
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import hu.bbara.purefin.R
import hu.bbara.purefin.core.feature.downloads.DownloadsViewModel
import hu.bbara.purefin.core.model.EpisodeUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.ui.common.TurnOffSmartDownloadsDialog
import hu.bbara.purefin.ui.common.card.MediaImageCard
import hu.bbara.purefin.ui.model.MediaAction
import java.util.UUID

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DownloadsContent(
    gridState: LazyGridState,
    onBrowse: (() -> Unit)?,
    modifier: Modifier = Modifier,
    viewModel: DownloadsViewModel = hiltViewModel(),
) {
    val loadedDownloads by viewModel.downloads.collectAsStateWithLifecycle(initialValue = null)
    val activeDownloads = viewModel.activeDownloads.collectAsStateWithLifecycle()

    val smartSeries = viewModel.smartDownloadSeries.collectAsStateWithLifecycle()
    val storageUsage = viewModel.storageUsage.collectAsStateWithLifecycle()

    val removeLabel = stringResource(R.string.browse_remove_download)
    var pendingRemoval by remember { mutableStateOf<MediaUiModel?>(null) }
    var pendingTurnOff by remember { mutableStateOf<UUID?>(null) }

    val downloads = loadedDownloads
    if (downloads == null) {
        Column(
            modifier = modifier.fillMaxSize(),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            LoadingIndicator()
        }
        return
    }

    val isEmpty = downloads.isEmpty && activeDownloads.value.isEmpty() && smartSeries.value.isEmpty()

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
                text = stringResource(R.string.downloads_empty_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = stringResource(R.string.downloads_empty_message),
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
                    Text(text = stringResource(R.string.downloads_browse_library))
                }
            }
        }
        return
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 120.dp),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = modifier
            .testTag(DownloadsGridTag)
            .background(MaterialTheme.colorScheme.background)
    ) {
        storageUsage.value?.let { usage ->
            item(key = "storage-usage", span = { GridItemSpan(maxLineSpan) }) {
                val context = LocalContext.current
                Text(
                    text = stringResource(
                        R.string.downloads_storage_usage,
                        Formatter.formatShortFileSize(context, usage.usedBytes),
                        Formatter.formatShortFileSize(context, usage.freeBytes)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag(DownloadsStorageUsageTag)
                )
            }
        }
        if (smartSeries.value.isNotEmpty()) {
            item(key = "smart-header", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.downloads_section_smart),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            item(key = "smart-items", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    smartSeries.value.forEachIndexed { index, info ->
                        key(info.seriesId) {
                            SmartDownloadSeriesRow(
                                info = info,
                                onClick = { viewModel.onSeriesSelected(info.seriesId) },
                                onTurnOff = { pendingTurnOff = info.seriesId },
                                index = index,
                                count = smartSeries.value.size,
                                modifier = Modifier.testTag("$DownloadsSmartItemTagPrefix${info.seriesId}")
                            )
                        }
                    }
                }
            }
        }
        if (activeDownloads.value.isNotEmpty()) {
            item(key = "downloading-header", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = stringResource(R.string.downloads_section_downloading),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            item(key = "downloading-items", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    activeDownloads.value.forEachIndexed { index, item ->
                        key(item.contentId) {
                            DownloadingItemRow(
                                item = item,
                                onCancel = { viewModel.cancelDownload(it) },
                                index = index,
                                count = activeDownloads.value.size,
                                modifier = Modifier.testTag("$DownloadsActiveItemTagPrefix${item.contentId}")
                            )
                        }
                    }
                }
            }
            if (!downloads.isEmpty) {
                item(key = "downloaded-header", span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.downloads_section_downloaded),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            }
        }
        items(downloads.movies, key = { item -> item.media.id }) { item ->
            val popupActions = remember(item.media) {
                listOf(MediaAction(name = removeLabel) { pendingRemoval = item.media })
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
        downloads.series.forEach { series ->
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
            item(key = "series-episodes-${series.seriesId}", span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    series.episodes.forEachIndexed { index, episode ->
                        key(episode.media.id) {
                            DownloadedEpisodeRow(
                                episode = episode,
                                onClick = { viewModel.onEpisodeSelected(episode.media) },
                                onLongClick = { pendingRemoval = episode.media },
                                index = index,
                                count = series.episodes.size,
                                modifier = Modifier.testTag("$DownloadsItemTagPrefix${episode.media.id}")
                            )
                        }
                    }
                }
            }
        }
    }

    pendingTurnOff?.let { seriesId ->
        TurnOffSmartDownloadsDialog(
            onKeepEpisodes = {
                viewModel.disableSmartDownload(seriesId, deleteEpisodes = false)
                pendingTurnOff = null
            },
            onDeleteEpisodes = {
                viewModel.disableSmartDownload(seriesId, deleteEpisodes = true)
                pendingTurnOff = null
            },
            onDismiss = { pendingTurnOff = null }
        )
    }

    pendingRemoval?.let { media ->
        AlertDialog(
            onDismissRequest = { pendingRemoval = null },
            title = { Text(text = stringResource(R.string.downloads_remove_title)) },
            text = { Text(text = stringResource(R.string.downloads_remove_message, if (media is EpisodeUiModel) media.secondaryText else media.primaryText)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.removeDownload(media)
                        pendingRemoval = null
                    }
                ) {
                    Text(text = stringResource(R.string.downloads_remove_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRemoval = null }) {
                    Text(text = stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

internal const val DownloadsEmptyStateTag = "downloads-empty-state"
internal const val DownloadsBrowseButtonTag = "downloads-browse-button"
internal const val DownloadsGridTag = "downloads-grid"
internal const val DownloadsActiveItemTagPrefix = "downloads-active-item-"
internal const val DownloadsStorageUsageTag = "downloads-storage-usage"
internal const val DownloadsSmartItemTagPrefix = "downloads-smart-item-"
internal const val DownloadsItemTagPrefix = "downloads-item-"
