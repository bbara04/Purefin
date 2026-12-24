package hu.bbara.purefin.ui.screen.series.components

import android.text.format.Formatter
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import hu.bbara.purefin.R
import hu.bbara.purefin.core.download.DownloadState
import hu.bbara.purefin.core.feature.content.series.SeriesViewModel
import hu.bbara.purefin.core.image.ArtworkKind
import hu.bbara.purefin.core.image.ImageUrlBuilder
import hu.bbara.purefin.model.Episode
import hu.bbara.purefin.model.Season
import hu.bbara.purefin.model.episodeLabel
import hu.bbara.purefin.ui.common.CastButton
import hu.bbara.purefin.ui.common.badge.WatchStateBadge
import hu.bbara.purefin.ui.common.bar.MediaProgressBar
import hu.bbara.purefin.ui.common.button.GhostIconButton
import hu.bbara.purefin.ui.common.image.PurefinAsyncImage
import hu.bbara.purefin.ui.common.media.MediaOverflowMenu
import hu.bbara.purefin.ui.common.media.MediaOverflowMenuItem
import hu.bbara.purefin.core.text.displayName
import hu.bbara.purefin.ui.common.text.asString
import hu.bbara.purefin.ui.model.MediaAction
import hu.bbara.purefin.ui.screen.home.components.DefaultTopBar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeriesTopBar(
    menuItems: List<MediaOverflowMenuItem>,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    scrollBehavior: TopAppBarScrollBehavior? = null
) {
    DefaultTopBar(
        leftActions = {
            GhostIconButton(
                onClick = onBack,
                icon = Icons.Outlined.ArrowBack,
                contentDescription = stringResource(R.string.common_back))
        },
        rightActions = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CastButton()
                MediaOverflowMenu(items = menuItems)
            }
        },
        withIcon = false,
        scrollBehavior = scrollBehavior,
        transparentUntilScrolled = true,
    )
}

internal enum class SeriesDownloadOption {
    SEASON,
    SERIES,
    SMART
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DownloadOptionsBottomSheet(
    selectedSeasonName: String,
    seasonEpisodeCount: Int,
    seriesEpisodeCount: Int,
    seriesDownloadState: DownloadState,
    seasonDownloadState: DownloadState,
    isSmartDownloadEnabled: Boolean,
    onDownloadOptionSelected: (SeriesDownloadOption) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(SeriesDownloadDialogTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = stringResource(R.string.series_download_options_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.series_download_options_message),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            DownloadOptionRow(
                title = stringResource(R.string.series_download_season_title, episodeCountLabel(seasonEpisodeCount)),
                supportingText = when (seasonDownloadState) {
                    is DownloadState.Downloaded -> stringResource(R.string.series_season_already_downloaded, selectedSeasonName)
                    is DownloadState.Downloading -> stringResource(R.string.series_season_downloading, selectedSeasonName)
                    else -> stringResource(R.string.series_season_save_episodes, selectedSeasonName)
                },
                icon = Icons.Outlined.Download,
                onClick = { onDownloadOptionSelected(SeriesDownloadOption.SEASON) },
                enabled = seasonDownloadState is DownloadState.NotDownloaded,
                modifier = Modifier.testTag(SeriesDownloadSeasonButtonTag)
            )
            DownloadOptionRow(
                title = stringResource(R.string.series_download_series_title, episodeCountLabel(seriesEpisodeCount)),
                supportingText = when (seriesDownloadState) {
                    is DownloadState.Downloaded -> stringResource(R.string.series_all_episodes_downloaded)
                    is DownloadState.Downloading -> stringResource(R.string.series_all_episodes_downloading)
                    else -> stringResource(R.string.series_save_all_episodes)
                },
                icon = Icons.Outlined.Download,
                onClick = { onDownloadOptionSelected(SeriesDownloadOption.SERIES) },
                enabled = seriesDownloadState is DownloadState.NotDownloaded,
                modifier = Modifier.testTag(SeriesDownloadAllButtonTag)
            )
            DownloadOptionRow(
                title = stringResource(R.string.series_smart_downloads_title),
                supportingText = stringResource(
                    if (isSmartDownloadEnabled) {
                        R.string.series_manage_smart_downloads_description
                    } else {
                        R.string.series_smart_downloads_description
                    }
                ),
                icon = Icons.Outlined.AutoAwesome,
                onClick = { onDownloadOptionSelected(SeriesDownloadOption.SMART) },
                modifier = Modifier.testTag(SeriesSmartDownloadButtonTag)
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SmartDownloadCountSheet(
    countOptions: List<Int>,
    selectedCount: Int,
    estimatedBytes: Long?,
    isEditing: Boolean,
    onCountSelected: (Int) -> Unit,
    onConfirm: () -> Unit,
    onTurnOff: () -> Unit,
    onBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(SeriesSmartDownloadCountSheetTag),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = scheme.onSurface
                    )
                }
                Column(
                    modifier = Modifier.padding(start = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = stringResource(R.string.series_smart_downloads_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.series_smart_downloads_sheet_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectableGroup()
            ) {
                countOptions.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = option == selectedCount,
                                onClick = { onCountSelected(option) },
                                role = Role.RadioButton
                            )
                            .padding(horizontal = 24.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        RadioButton(selected = option == selectedCount, onClick = null)
                        Text(
                            text = episodeCountLabel(option),
                            style = MaterialTheme.typography.bodyLarge,
                            color = scheme.onSurface
                        )
                    }
                }
            }

            if (estimatedBytes != null) {
                Text(
                    text = stringResource(
                        R.string.series_smart_downloads_estimate,
                        Formatter.formatShortFileSize(LocalContext.current, estimatedBytes)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                )
            }

            Button(
                onClick = onConfirm,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 8.dp)
                    .testTag(SeriesSmartDownloadConfirmButtonTag)
            ) {
                Text(
                    stringResource(
                        if (isEditing) R.string.series_save_smart_downloads else R.string.series_enable_smart_downloads
                    )
                )
            }
            if (isEditing) {
                TextButton(
                    onClick = onTurnOff,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                ) {
                    Text(
                        text = stringResource(R.string.series_turn_off_smart_downloads),
                        color = scheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun episodeCountLabel(count: Int): String =
    pluralStringResource(R.plurals.series_episode_count, count, count)

@Composable
private fun DownloadOptionRow(
    title: String,
    supportingText: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    enabled: Boolean = true,
) {
    val contentColor = if (!enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val supportingColor = if (!enabled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else if (destructive) {
        MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    ListItem(
        headlineContent = {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = contentColor
            )
        },
        supportingContent = {
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodyMedium,
                color = supportingColor
            )
        },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier.clickable(enabled = enabled, onClick = onClick)
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeasonTabs(
    seasons: List<Season>,
    selectedSeason: Season?,
    modifier: Modifier = Modifier,
    onSelect: (Season) -> Unit
) {
    var showBottomSheet by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .clickable { showBottomSheet = true }
            .testTag(SeriesSeasonSelectorTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = selectedSeason?.displayName()?.asString() ?: stringResource(R.string.series_select_season),
            style = MaterialTheme.typography.titleMedium,
            color = scheme.onSurface
        )
        Icon(
            imageVector = Icons.Outlined.ArrowDropDown,
            contentDescription = stringResource(R.string.series_select_season_content_description),
            tint = scheme.onSurfaceVariant
        )
    }

    if (showBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.series_select_season),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp)
                    )
                }

                items(seasons) { season ->
                    ListItem(
                        headlineContent = {
                            Text(text = season.displayName().asString())
                        },
                        leadingContent = if (season == selectedSeason) {
                            {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = null,
                                    tint = scheme.primary
                                )
                            }
                        } else null,
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            onSelect(season)
                            showBottomSheet = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
internal fun EpisodeCarousel(episodes: List<Episode>, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag(SeriesEpisodeCarouselTag),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        episodes.forEach { episode ->
            EpisodeCard(episode = episode)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun EpisodeCard(
    viewModel: SeriesViewModel = hiltViewModel(),
    episode: Episode
) {
    val scheme = MaterialTheme.colorScheme
    val mutedStrong = scheme.onSurfaceVariant.copy(alpha = 0.7f)
    var showBottomSheet by remember { mutableStateOf(false) }
    val markAsWatched = stringResource(R.string.common_mark_as_watched)
    val markAsUnwatched = stringResource(R.string.common_mark_as_unwatched)
    val popupActions = remember(episode.id, markAsWatched, markAsUnwatched) {
        listOf(
            MediaAction(name = markAsWatched) {
                viewModel.markEpisodeAsWatched(episode.id, true)
            },
            MediaAction(name = markAsUnwatched) {
                viewModel.markEpisodeAsWatched(episode.id, false)
            }
        )
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("$SeriesEpisodeCardTagPrefix${episode.id}")
            .combinedClickable(
                onClick = {
                    viewModel.onSelectEpisode(
                        seriesId = episode.seriesId,
                        seasonId = episode.seasonId,
                        episodeId = episode.id
                    )
                },
                onLongClick = { showBottomSheet = true }
            ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(132.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.surface)
                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(12.dp))
        ) {
            PurefinAsyncImage(
                model = ImageUrlBuilder.finishImageUrl(episode.imageUrlPrefix, ArtworkKind.PRIMARY),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(scheme.background.copy(alpha = 0.2f))
            )
            if (episode.watched.not() && (episode.progress ?: 0.0) > 0) {
                MediaProgressBar(
                    progress = (episode.progress ?: 0.0).toFloat().div(100),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                )
            } else {
                WatchStateBadge(
                    watched = episode.watched,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = episode.title,
                color = scheme.onBackground,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = stringResource(
                    R.string.details_episode_label_runtime,
                    episodeLabel(episode.seasonIndex, episode.index),
                    episode.runtime
                ),
                color = mutedStrong,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (episode.synopsis.isNotBlank()) {
                Text(
                    text = episode.synopsis,
                    color = mutedStrong,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }

    if (showBottomSheet) {
        ModalBottomSheet(
            onDismissRequest = { showBottomSheet = false },
            modifier = Modifier.testTag(SeriesEpisodeActionsDialogTag),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp)
            ) {
                popupActions.forEach { action ->
                    ListItem(
                        headlineContent = { Text(text = action.name) },
                        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                        modifier = Modifier.clickable {
                            action.onClick()
                            showBottomSheet = false
                        }
                    )
                }
            }
        }
    }
}

internal const val SeriesPlayButtonTag = "series-play-button"
internal const val SeriesAddButtonTag = "series-add-button"
internal const val SeriesDownloadButtonTag = "series-download-button"
internal const val SeriesWatchedButtonTag = "series-watched-button"
internal const val SeriesFavoriteButtonTag = "series-favorite-button"
internal const val SeriesDownloadDialogTag = "series-download-dialog"
internal const val SeriesDownloadSeasonButtonTag = "series-download-season-button"
internal const val SeriesDownloadAllButtonTag = "series-download-all-button"
internal const val SeriesSmartDownloadButtonTag = "series-smart-download-button"
internal const val SeriesSmartDownloadCountSheetTag = "series-smart-download-count-sheet"
internal const val SeriesSmartDownloadConfirmButtonTag = "series-smart-download-confirm-button"
internal const val SeriesSeasonSelectorTag = "series-season-selector"
internal const val SeriesEpisodeCarouselTag = "series-episode-carousel"
internal const val SeriesEpisodeCardTagPrefix = "series-episode-card-"
internal const val SeriesEpisodeActionsDialogTag = "series-episode-actions-dialog"

