package hu.bbara.purefin.ui.screen.series

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import hu.bbara.purefin.core.feature.content.series.SeriesViewModel
import hu.bbara.purefin.core.navigation.SeriesDto
import hu.bbara.purefin.model.Episode
import hu.bbara.purefin.model.Season
import hu.bbara.purefin.model.Series
import hu.bbara.purefin.tv.R
import hu.bbara.purefin.ui.common.TvErrorState
import hu.bbara.purefin.ui.common.media.MediaDetailHorizontalPadding
import hu.bbara.purefin.ui.common.media.TvCastRow
import hu.bbara.purefin.ui.common.media.TvMediaDetailBodyBox
import hu.bbara.purefin.ui.common.media.TvMediaDetailScaffold
import hu.bbara.purefin.ui.common.media.tvMediaDetailBackgroundImageUrl
import hu.bbara.purefin.ui.screen.series.components.SeriesFirstSeasonTabTag
import hu.bbara.purefin.ui.screen.series.components.TvEpisodeCarousel
import hu.bbara.purefin.ui.screen.series.components.TvSeasonTabs
import hu.bbara.purefin.ui.screen.series.components.TvSeriesHeroSection
import hu.bbara.purefin.ui.screen.waiting.PurefinWaitingScreen
import java.util.UUID
import androidx.tv.material3.Text as TvText

@Composable
fun TvSeriesScreen(
    series: SeriesDto,
    focusedSeasonId: UUID? = null,
    focusedEpisodeId: UUID? = null,
    modifier: Modifier = Modifier,
    viewModel: SeriesViewModel = hiltViewModel()
) {
    LaunchedEffect(series) {
        viewModel.selectSeries(series)
    }

    val series = viewModel.series.collectAsStateWithLifecycle()

    val seriesData = series.value
    val loadFailed = viewModel.loadFailed.collectAsStateWithLifecycle()
    if (seriesData != null) {
        TvSeriesScreenContent(
            series = seriesData,
            selectSeason = viewModel::selectSeason,
            onPlayEpisode = viewModel::onPlayEpisode,
            onSetFavorite = viewModel::setFavorite,
            onMarkAsWatched = viewModel::markAsWatched,
            focusedSeasonId = focusedSeasonId,
            focusedEpisodeId = focusedEpisodeId,
            modifier = modifier
        )
    } else if (loadFailed.value) {
        TvErrorState(
            message = stringResource(R.string.tv_series_error_message),
            onRetry = viewModel::retry,
            modifier = modifier
        )
    } else {
        PurefinWaitingScreen()
    }
}

@Composable
internal fun TvSeriesScreenContent(
    series: Series,
    selectSeason: (UUID, UUID) -> Unit,
    onPlayEpisode: (UUID) -> Unit,
    onSetFavorite: (Boolean) -> Unit = {},
    onMarkAsWatched: (Boolean) -> Unit = {},
    focusedSeasonId: UUID? = null,
    focusedEpisodeId: UUID? = null,
    modifier: Modifier = Modifier,
) {
    val defaultSeason = series.defaultSeason(focusedSeasonId)
    var selectedSeasonId by remember(series.id, focusedSeasonId) {
        mutableStateOf(defaultSeason?.id)
    }
    val selectedSeason = series.allSeasons.firstOrNull { it.id == selectedSeasonId } ?: defaultSeason
    val initialFocusSeasonId = defaultSeason?.id
    val initialFocusSeason = initialFocusSeasonId?.let { seasonId ->
        series.allSeasons.firstOrNull { it.id == seasonId }
    } ?: defaultSeason
    val initialFocusedEpisodeId = initialFocusSeason?.focusTargetEpisodeId(focusedEpisodeId)
    val seasonTabFocusRequester = remember { FocusRequester() }
    var requestedInitialEpisodeFocus by remember(series.id, focusedSeasonId, focusedEpisodeId) {
        mutableStateOf(false)
    }
    var requestedInitialSeasonFocus by remember(series.id, focusedSeasonId, focusedEpisodeId) {
        mutableStateOf(false)
    }
    val waitingForInitialEpisodes = initialFocusedEpisodeId == null &&
        initialFocusSeason?.episodes?.isEmpty() == true &&
        initialFocusSeason.episodeCount > 0

    LaunchedEffect(series.id, selectedSeason?.id) {
        selectedSeason?.let { selectSeason(series.id, it.id) }
    }

    TvMediaDetailScaffold(
        resetScrollKey = series.id,
        modifier = modifier
    ) {
        TvMediaDetailBodyBox(
            backgroundImageUrl = tvMediaDetailBackgroundImageUrl(series.imageUrlPrefix),
            modifier = Modifier.fillMaxSize(),
            heightFraction = 1f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MediaDetailHorizontalPadding)
            ) {
                TvSeriesHeroSection(
                    series = series,
                    onSetFavorite = onSetFavorite,
                    onMarkAsWatched = onMarkAsWatched,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (selectedSeason != null) {
                    TvSeasonTabs(
                        seasons = series.allSeasons,
                        selectedSeason = selectedSeason,
                        selectedItemFocusRequester = seasonTabFocusRequester,
                        firstItemTestTag = SeriesFirstSeasonTabTag,
                        requestSelectedItemFocus = initialFocusedEpisodeId == null &&
                            !waitingForInitialEpisodes &&
                            !requestedInitialSeasonFocus,
                        onSelectedItemFocusRequested = { requestedInitialSeasonFocus = true },
                        onSelect = { selectedSeasonId = it.id },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    TvEpisodeCarousel(
                        episodes = selectedSeason.episodes,
                        onPlayEpisode = { onPlayEpisode(it.id) },
                        focusedEpisodeId = initialFocusedEpisodeId,
                        requestFocus = selectedSeason.id == initialFocusSeasonId && !requestedInitialEpisodeFocus,
                        onFocusRequested = { requestedInitialEpisodeFocus = true },
                        upFocusRequester = seasonTabFocusRequester,
                        modifier = Modifier.fillMaxWidth()
                    )
                    TvCastRow(
                        cast = series.cast,
                        modifier = Modifier.padding(top = 16.dp)
                    )
                } else {
                    TvText(
                        text = stringResource(R.string.tv_series_loading_seasons),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                }
            }
        }
    }
}

private fun Series.defaultSeason(focusedSeasonId: UUID?): Season? {
    if (focusedSeasonId != null) {
        allSeasons.firstOrNull { it.id == focusedSeasonId }?.let { return it }
    }

    return allSeasons.firstOrNull { it.unwatchedEpisodeCount > 0 } ?: allSeasons.firstOrNull()
}

private fun Season.nextUpEpisode(): Episode? {
    return episodes.firstOrNull { !it.watched } ?: episodes.firstOrNull()
}

private fun Season.focusTargetEpisodeId(focusedEpisodeId: UUID?): UUID? {
    val focusedEpisode = episodes.firstOrNull { it.id == focusedEpisodeId }
    return focusedEpisode?.id ?: nextUpEpisode()?.id
}
