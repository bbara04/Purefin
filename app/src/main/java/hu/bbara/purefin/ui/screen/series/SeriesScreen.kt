package hu.bbara.purefin.ui.screen.series

import android.content.Intent
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Done
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RemoveDone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.bbara.purefin.R
import hu.bbara.purefin.core.download.DownloadState
import hu.bbara.purefin.core.feature.content.series.SeriesViewModel
import hu.bbara.purefin.core.image.ArtworkKind
import hu.bbara.purefin.core.image.ImageUrlBuilder
import hu.bbara.purefin.core.navigation.EpisodeDto
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.core.navigation.SeriesDto
import hu.bbara.purefin.model.CastMember
import hu.bbara.purefin.model.Episode
import hu.bbara.purefin.model.Season
import hu.bbara.purefin.model.Series
import hu.bbara.purefin.model.episodeLabel
import hu.bbara.purefin.navigation.LocalNavigationManager
import hu.bbara.purefin.player.PlayerActivity
import hu.bbara.purefin.ui.common.ErrorState
import hu.bbara.purefin.ui.common.TurnOffSmartDownloadsDialog
import hu.bbara.purefin.ui.common.media.MediaDetailActionsUiModel
import hu.bbara.purefin.ui.common.media.MediaDetailCastUiModel
import hu.bbara.purefin.ui.common.media.MediaDetailPrimaryActionUiModel
import hu.bbara.purefin.ui.common.media.MediaDetailScaffold
import hu.bbara.purefin.ui.common.media.MediaDetailScaffoldUiModel
import hu.bbara.purefin.ui.common.media.MediaDetailSecondaryActionUiModel
import hu.bbara.purefin.ui.common.media.MediaDetailSynopsisUiModel
import hu.bbara.purefin.ui.common.media.MediaOverflowMenuItem
import hu.bbara.purefin.ui.common.media.RefreshFailureSnackbar
import hu.bbara.purefin.ui.common.media.mediaPlayButtonText
import hu.bbara.purefin.ui.common.media.mediaPlaybackProgress
import hu.bbara.purefin.ui.common.media.rememberPersonSheet
import hu.bbara.purefin.ui.common.permission.rememberNotificationPermissionGate
import hu.bbara.purefin.ui.common.rememberCastAwarePlay
import hu.bbara.purefin.core.text.displayName
import hu.bbara.purefin.ui.common.text.asString
import hu.bbara.purefin.ui.screen.series.components.DownloadOptionsBottomSheet
import hu.bbara.purefin.ui.screen.series.components.EpisodeCarousel
import hu.bbara.purefin.ui.screen.series.components.SeasonTabs
import hu.bbara.purefin.ui.screen.series.components.SeriesDownloadButtonTag
import hu.bbara.purefin.ui.screen.series.components.SeriesDownloadOption
import hu.bbara.purefin.ui.screen.series.components.SeriesFavoriteButtonTag
import hu.bbara.purefin.ui.screen.series.components.SeriesPlayButtonTag
import hu.bbara.purefin.ui.screen.series.components.SeriesTopBar
import hu.bbara.purefin.ui.screen.series.components.SeriesWatchedButtonTag
import hu.bbara.purefin.ui.screen.series.components.SmartDownloadCountSheet
import hu.bbara.purefin.ui.screen.waiting.PurefinWaitingScreen
import java.util.UUID
import kotlinx.coroutines.launch

@Composable
fun SeriesScreen(
    series: SeriesDto,
    modifier: Modifier = Modifier,
    viewModel: SeriesViewModel = hiltViewModel()
) {
    LaunchedEffect(series) {
        viewModel.selectSeries(series)
    }

    val seriesState = viewModel.series.collectAsStateWithLifecycle()
    val loadFailed = viewModel.loadFailed.collectAsStateWithLifecycle()
    val requestNotificationPermission = rememberNotificationPermissionGate()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    val refreshFailed by viewModel.refreshFailed.collectAsStateWithLifecycle()
    RefreshFailureSnackbar(refreshFailed, snackbarHostState, viewModel::onRefreshFailureShown)
    val nextEpisode by viewModel.nextEpisode.collectAsStateWithLifecycle()
    // Resolved again after returning from the player or another page.
    LifecycleResumeEffect(series) {
        viewModel.resolveNextEpisode()
        onPauseOrDispose {}
    }

    val seriesData = seriesState.value
    if (seriesData != null) {
        LaunchedEffect(seriesData) {
            viewModel.observeSeriesDownloadState(seriesData)
        }
        val seriesDownloadState = viewModel.seriesDownloadState.collectAsStateWithLifecycle().value
        val seasonDownloadState = viewModel.seasonDownloadState.collectAsStateWithLifecycle().value
        val isSmartDownloadEnabled = viewModel.isSmartDownloadEnabled.collectAsStateWithLifecycle().value
        val smartDownloadDefaultCount = viewModel.smartDownloadDefaultCount.collectAsStateWithLifecycle().value
        var smartDownloadCount by remember { mutableStateOf(smartDownloadDefaultCount) }
        val smartDownloadCountOptions = remember { listOf(1, 3, 5, 10, 15) }
        var showSmartDownloadCountSheet by remember { mutableStateOf(false) }
        var showTurnOffSmartDownloadsDialog by remember { mutableStateOf(false) }
        val smartDownloadEstimate = viewModel.smartDownloadEstimate.collectAsStateWithLifecycle().value
        LaunchedEffect(showSmartDownloadCountSheet, smartDownloadCount) {
            if (showSmartDownloadCountSheet) {
                viewModel.updateSmartDownloadEstimate(seriesData.id, smartDownloadCount)
            }
        }

        fun canPerformDownloadOption(option: SeriesDownloadOption): Boolean =
            option.canPerform(
                seriesDownloadState = seriesDownloadState,
                seasonDownloadState = seasonDownloadState
            )

        fun performDownloadOption(option: SeriesDownloadOption, selectedSeason: Season) {
            when (option) {
                SeriesDownloadOption.SEASON ->
                    viewModel.downloadSeason(seriesData.id, selectedSeason.id)

                SeriesDownloadOption.SERIES ->
                    viewModel.downloadSeries(seriesData)

                SeriesDownloadOption.SMART -> coroutineScope.launch {
                    smartDownloadCount = if (isSmartDownloadEnabled) {
                        viewModel.getSmartDownloadCount(seriesData.id) ?: smartDownloadDefaultCount
                    } else {
                        smartDownloadDefaultCount
                    }
                    showSmartDownloadCountSheet = true
                }
            }
        }

        SeriesScreenInternal(
            series = seriesData,
            selectSeason = viewModel::selectSeason,
            seriesDownloadState = seriesDownloadState,
            seasonDownloadState = seasonDownloadState,
            isSmartDownloadEnabled = isSmartDownloadEnabled,
            onDownloadOptionSelected = { option, selectedSeason ->
                if (canPerformDownloadOption(option)) {
                    if (option.requiresNotificationPermission()) {
                        requestNotificationPermission {
                            performDownloadOption(option, selectedSeason)
                        }
                    } else {
                        performDownloadOption(option, selectedSeason)
                    }
                }
            },
            onObserveSeasonDownloadState = viewModel::observeSeasonDownloadState,
            onBack = viewModel::onGoHome,
            onMarkAsWatched = viewModel::markAsWatched,
            onSetFavorite = viewModel::setFavorite,
            offline = series.offline,
            snackbarHostState = snackbarHostState,
            resolvedEpisode = nextEpisode?.takeIf { it.seriesId == seriesData.id },
            onRefresh = viewModel::refresh,
            onPersonClick = rememberPersonSheet(offline = series.offline),
            modifier = modifier
        )

        if (showSmartDownloadCountSheet) {
            val smartDownloadsOnText = pluralStringResource(
                R.plurals.series_smart_downloads_on_count,
                smartDownloadCount,
                smartDownloadCount
            )
            SmartDownloadCountSheet(
                countOptions = remember {
                    (smartDownloadCountOptions + smartDownloadCount).distinct().sorted()
                },
                selectedCount = smartDownloadCount,
                estimatedBytes = smartDownloadEstimate,
                isEditing = isSmartDownloadEnabled,
                onCountSelected = { smartDownloadCount = it },
                onConfirm = {
                    showSmartDownloadCountSheet = false
                    requestNotificationPermission {
                        viewModel.enableSmartDownload(seriesData.id, smartDownloadCount)
                        coroutineScope.launch {
                            snackbarHostState.showSnackbar(smartDownloadsOnText)
                        }
                    }
                },
                onTurnOff = {
                    showSmartDownloadCountSheet = false
                    showTurnOffSmartDownloadsDialog = true
                },
                onBack = { showSmartDownloadCountSheet = false },
                onDismiss = { showSmartDownloadCountSheet = false }
            )
        }

        if (showTurnOffSmartDownloadsDialog) {
            TurnOffSmartDownloadsDialog(
                onKeepEpisodes = {
                    showTurnOffSmartDownloadsDialog = false
                    viewModel.disableSmartDownload(seriesData.id, deleteEpisodes = false)
                },
                onDeleteEpisodes = {
                    showTurnOffSmartDownloadsDialog = false
                    viewModel.disableSmartDownload(seriesData.id, deleteEpisodes = true)
                },
                onDismiss = { showTurnOffSmartDownloadsDialog = false }
            )
        }
    } else if (loadFailed.value) {
        ErrorState(message = stringResource(R.string.details_load_series_failed), onRetry = viewModel::retry)
    } else {
        PurefinWaitingScreen()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeriesScreenInternal(
    series: Series,
    selectSeason: (UUID, UUID) -> Unit,
    seriesDownloadState: DownloadState,
    seasonDownloadState: DownloadState,
    isSmartDownloadEnabled: Boolean,
    onDownloadOptionSelected: (SeriesDownloadOption, Season) -> Unit,
    onObserveSeasonDownloadState: (List<Episode>) -> Unit,
    onBack: () -> Unit,
    onMarkAsWatched: (Boolean) -> Unit = {},
    onSetFavorite: (Boolean) -> Unit = {},
    offline: Boolean,
    snackbarHostState: SnackbarHostState,
    resolvedEpisode: Episode? = null,
    onRefresh: () -> Unit = {},
    onPersonClick: ((CastMember) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current
    val navigationManager = LocalNavigationManager.current
    var showDownloadDialog by remember { mutableStateOf(false) }
    var showMarkAsWatchedDialog by remember { mutableStateOf(false) }

    fun getDefaultSeason(): Season? {
        return series.allSeasons.firstOrNull { it.unwatchedEpisodeCount > 0 } ?: series.allSeasons.firstOrNull()
    }

    // Null until the user picks a tab; the season of the episode to play is shown until then.
    var selectedSeasonId by remember(series.id) { mutableStateOf<UUID?>(null) }
    val selectedSeason = series.allSeasons.firstOrNull { it.id == selectedSeasonId }
        ?: series.allSeasons.firstOrNull { it.id == resolvedEpisode?.seasonId }
        ?: getDefaultSeason()
    // The local rule stands in while the episode is being resolved, and for offline series.
    val nextUpEpisode = resolvedEpisode
        ?: selectedSeason?.episodes?.firstOrNull { !it.watched }
        ?: selectedSeason?.episodes?.firstOrNull()
    val playAction = rememberCastAwarePlay(
        mediaId = nextUpEpisode?.id,
        launchLocal = { intent ->
            nextUpEpisode?.let { episode ->
                navigationManager.navigate(
                    Route.EpisodeRoute(
                        EpisodeDto(
                            id = episode.id,
                            seasonId = episode.seasonId,
                            seriesId = episode.seriesId,
                            offline = offline,
                        )
                    )
                )
                context.startActivity(intent)
            }
        },
    )

    LaunchedEffect(series.id, selectedSeason?.id) {
        selectedSeason?.let { selectSeason(series.id, it.id) }
    }

    LaunchedEffect(selectedSeason?.id, selectedSeason?.episodes) {
        selectedSeason?.let { onObserveSeasonDownloadState(it.episodes) }
    }

    val seriesWatched = series.unwatchedEpisodeCount == 0
    val menuItems = listOf(
        MediaOverflowMenuItem(
            text = stringResource(
                if (seriesWatched) {
                    R.string.details_mark_series_unwatched
                } else {
                    R.string.details_mark_series_watched
                }
            ),
            icon = if (seriesWatched) Icons.Outlined.RemoveDone else Icons.Outlined.Done,
            onClick = {
                if (seriesWatched) onMarkAsWatched(false) else showMarkAsWatchedDialog = true
            }
        ),
        MediaOverflowMenuItem(
            text = stringResource(R.string.common_refresh),
            icon = Icons.Outlined.Refresh,
            onClick = onRefresh
        ),
    )

    MediaDetailScaffold(
        onPersonClick = onPersonClick,
        uiModel = series.toMediaDetailScaffoldUiModel(
            selectedSeason = selectedSeason,
            nextUpEpisode = nextUpEpisode,
            onPlayClick = playAction,
            downloadIcon = if (isSmartDownloadEnabled || seriesDownloadState is DownloadState.Downloaded) {
                Icons.Outlined.DownloadDone
            } else {
                Icons.Outlined.Download
            },
            onDownloadClick = { showDownloadDialog = true },
            onMarkAsWatched = { watched ->
                if (watched) {
                    showMarkAsWatchedDialog = true
                } else {
                    onMarkAsWatched(false)
                }
            },
            onSetFavorite = onSetFavorite,
            bodyColor = scheme.onSurface
        ),
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = { scrollBehavior ->
            SeriesTopBar(
                menuItems = menuItems,
                onBack = onBack,
                scrollBehavior = scrollBehavior
            )
        },
    ) { _modifier ->
        if (selectedSeason != null) {
            SeasonTabs(
                seasons = series.allSeasons,
                selectedSeason = selectedSeason,
                onSelect = { selectedSeasonId = it.id },
                modifier = _modifier
            )
            EpisodeCarousel(
                episodes = selectedSeason.episodes,
                modifier = _modifier
            )
        } else {
            Text(
                text = stringResource(R.string.series_loading_seasons),
                color = scheme.onSurfaceVariant,
                fontSize = 13.sp,
                modifier = _modifier
            )
        }
    }

    if (showDownloadDialog && selectedSeason != null) {
        DownloadOptionsBottomSheet(
            selectedSeasonName = selectedSeason.displayName().asString(),
            seasonEpisodeCount = selectedSeason.episodeCount,
            seriesEpisodeCount = series.allSeasons.sumOf { it.episodeCount },
            seriesDownloadState = seriesDownloadState,
            seasonDownloadState = seasonDownloadState,
            isSmartDownloadEnabled = isSmartDownloadEnabled,
            onDownloadOptionSelected = {
                showDownloadDialog = false
                onDownloadOptionSelected(it, selectedSeason)
            },
            onDismiss = { showDownloadDialog = false }
        )
    }

    if (showMarkAsWatchedDialog) {
        MarkSeriesAsWatchedConfirmationDialog(
            onConfirm = {
                showMarkAsWatchedDialog = false
                onMarkAsWatched(true)
            },
            onDismiss = { showMarkAsWatchedDialog = false }
        )
    }
}

@Composable
private fun Series.toMediaDetailScaffoldUiModel(
    selectedSeason: Season?,
    nextUpEpisode: Episode?,
    onPlayClick: () -> Unit,
    downloadIcon: ImageVector,
    onDownloadClick: () -> Unit,
    onMarkAsWatched: (Boolean) -> Unit,
    onSetFavorite: (Boolean) -> Unit,
    bodyColor: Color,
): MediaDetailScaffoldUiModel = MediaDetailScaffoldUiModel(
    imageUrl = ImageUrlBuilder.finishImageUrl(imageUrlPrefix, ArtworkKind.PRIMARY),
    title = name,
    titleFontSize = 30.sp,
    titleLineHeight = 36.sp,
    genres = genres,
    communityRating = communityRating,
    crew = MediaDetailCastUiModel(
        members = crew,
        titleRes = R.string.details_crew,
        isCrew = true,
        cardWidth = 84.dp,
        nameFontSize = 11.sp,
        roleFontSize = 10.sp
    ),
    metadataItems = listOf(
        year,
        pluralStringResource(R.plurals.series_season_count, seasonCount, seasonCount)
    ),
    actions = selectedSeason?.let {
        val seriesWatched = unwatchedEpisodeCount == 0
        val playButtonText = if (nextUpEpisode != null) {
            val resume = (nextUpEpisode.progress ?: 0.0) > 0.0 && !nextUpEpisode.watched
            stringResource(
                if (resume) R.string.details_resume_episode else R.string.details_play_episode,
                episodeLabel(nextUpEpisode.seasonIndex, nextUpEpisode.index)
            )
        } else {
            stringResource(mediaPlayButtonText(null, null))
        }
        MediaDetailActionsUiModel(
            primaryAction = MediaDetailPrimaryActionUiModel(
                text = playButtonText,
                progress = mediaPlaybackProgress(nextUpEpisode?.progress),
                onClick = onPlayClick,
                testTag = SeriesPlayButtonTag
            ),
            secondaryActions = listOf(
                MediaDetailSecondaryActionUiModel.MarkAsWatched(
                    watched = seriesWatched,
                    onClick = { onMarkAsWatched(!seriesWatched) },
                    testTag = SeriesWatchedButtonTag
                ),
                MediaDetailSecondaryActionUiModel.Favorite(
                    favorite = favorite,
                    onClick = { onSetFavorite(!favorite) },
                    testTag = SeriesFavoriteButtonTag
                ),
                MediaDetailSecondaryActionUiModel.Icon(
                    icon = downloadIcon,
                    contentDescription = stringResource(R.string.details_download_options),
                    onClick = onDownloadClick,
                    testTag = SeriesDownloadButtonTag
                )
            )
        )
    },
    synopsis = MediaDetailSynopsisUiModel(
        text = synopsis,
        bodyColor = bodyColor,
        bodyFontSize = 13.sp,
        bodyLineHeight = null,
        titleSpacing = 8.dp
    ),
    cast = if (cast.isNotEmpty()) {
        MediaDetailCastUiModel(
            members = cast,
            cardWidth = 84.dp,
            nameFontSize = 11.sp,
            roleFontSize = 10.sp
        )
    } else {
        null
    }
)

private fun SeriesDownloadOption.canPerform(
    seriesDownloadState: DownloadState,
    seasonDownloadState: DownloadState,
): Boolean = when (this) {
    SeriesDownloadOption.SEASON -> seasonDownloadState is DownloadState.NotDownloaded
    SeriesDownloadOption.SERIES -> seriesDownloadState is DownloadState.NotDownloaded
    SeriesDownloadOption.SMART -> true
}

private fun SeriesDownloadOption.requiresNotificationPermission(): Boolean = when (this) {
    SeriesDownloadOption.SEASON,
    SeriesDownloadOption.SERIES -> true
    // SMART requests the permission when the count sheet is confirmed.
    SeriesDownloadOption.SMART -> false
}

@Composable
private fun MarkSeriesAsWatchedConfirmationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.series_mark_watched_title)) },
        text = { Text(stringResource(R.string.series_mark_watched_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.common_mark_as_watched))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
