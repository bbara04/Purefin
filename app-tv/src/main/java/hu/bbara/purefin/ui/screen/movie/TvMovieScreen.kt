package hu.bbara.purefin.ui.screen.movie

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.ui.common.media.TvCastRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.hilt.navigation.compose.hiltViewModel
import hu.bbara.purefin.core.feature.content.movie.MovieScreenViewModel
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.core.navigation.MovieDto
import hu.bbara.purefin.tv.R
import hu.bbara.purefin.ui.common.TvErrorState
import hu.bbara.purefin.ui.common.media.MediaDetailHorizontalPadding
import hu.bbara.purefin.ui.common.media.TvMediaTrackDialog
import hu.bbara.purefin.core.data.AudioTrackChoice
import hu.bbara.purefin.core.data.MediaTrackChoices
import hu.bbara.purefin.core.data.MediaTrackSelection
import hu.bbara.purefin.core.data.SubtitleTrackChoice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import hu.bbara.purefin.ui.common.media.TvMediaDetailBodyBox
import hu.bbara.purefin.ui.common.media.TvMediaDetailScaffold
import hu.bbara.purefin.ui.common.media.tvMediaDetailBackgroundImageUrl
import hu.bbara.purefin.ui.screen.movie.components.TvMovieHeroSection
import hu.bbara.purefin.ui.screen.waiting.PurefinWaitingScreen

@Composable
fun TvMovieScreen(
    movie: MovieDto,
    viewModel: MovieScreenViewModel = hiltViewModel(),
    modifier: Modifier = Modifier
) {
    LaunchedEffect(movie) {
        viewModel.selectMovie(movie)
    }

    val movieItem = viewModel.movie.collectAsStateWithLifecycle()
    val loadFailed = viewModel.loadFailed.collectAsStateWithLifecycle()
    val trackChoices = viewModel.trackChoices.collectAsStateWithLifecycle()
    val trackSelection = viewModel.trackSelection.collectAsStateWithLifecycle()

    if (movieItem.value != null) {
        TvMovieScreenContent(
            movie = movieItem.value!!,
            onPlay = viewModel::onPlay,
            onPlayFromBeginning = viewModel::onPlayFromBeginning,
            onMarkAsWatched = viewModel::markAsWatched,
            onSetFavorite = viewModel::setFavorite,
            trackChoices = trackChoices.value,
            trackSelection = trackSelection.value,
            onSelectAudio = viewModel::selectAudio,
            onSelectSubtitle = viewModel::selectSubtitle,
            modifier = modifier
        )
    } else if (loadFailed.value) {
        TvErrorState(
            message = stringResource(R.string.tv_movie_error_message),
            onRetry = viewModel::retry,
            modifier = modifier
        )
    } else {
        PurefinWaitingScreen()
    }
}

@Composable
internal fun TvMovieScreenContent(
    movie: Movie,
    onPlay: () -> Unit,
    onSetFavorite: (Boolean) -> Unit = {},
    onPlayFromBeginning: () -> Unit = {},
    onMarkAsWatched: (Boolean) -> Unit = {},
    trackChoices: MediaTrackChoices? = null,
    trackSelection: MediaTrackSelection = MediaTrackSelection(),
    onSelectAudio: (AudioTrackChoice) -> Unit = {},
    onSelectSubtitle: (SubtitleTrackChoice?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val playFocusRequester = remember { FocusRequester() }
    var pickerType by remember { mutableStateOf<TvTrackPickerType?>(null) }
    val defaultLabel = stringResource(R.string.tv_media_track_default)
    val offLabel = stringResource(R.string.tv_media_subtitles_off)

    LaunchedEffect(movie.id) {
        withFrameNanos { }
        playFocusRequester.requestFocus()
    }

    TvMediaDetailScaffold(
        resetScrollKey = movie.id,
        modifier = modifier
    ) {
        TvMediaDetailBodyBox(
            backgroundImageUrl = tvMediaDetailBackgroundImageUrl(movie.imageUrlPrefix),
            modifier = Modifier.fillMaxSize(),
            heightFraction = 1f
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = MediaDetailHorizontalPadding)
            ) {
                TvMovieHeroSection(
                    movie = movie,
                    onPlay = onPlay,
                    onSetFavorite = onSetFavorite,
                    onPlayFromBeginning = onPlayFromBeginning,
                    onMarkAsWatched = onMarkAsWatched,
                    playFocusRequester = playFocusRequester,
                    audioTrack = trackSelection.audio?.title ?: defaultLabel,
                    subtitles = if (trackChoices == null) defaultLabel else trackSelection.subtitle?.title ?: offLabel,
                    onAudioClick = { pickerType = TvTrackPickerType.AUDIO }
                        .takeIf { trackChoices?.audio?.isNotEmpty() == true },
                    onSubtitlesClick = { pickerType = TvTrackPickerType.SUBTITLES }
                        .takeIf { trackChoices?.subtitles?.isNotEmpty() == true },
                    modifier = Modifier.fillMaxWidth()
                )
                TvCastRow(
                    cast = movie.cast,
                    modifier = Modifier.padding(top = 16.dp)
                )
            }
        }
    }

    if (trackChoices != null) {
        when (pickerType) {
            TvTrackPickerType.AUDIO -> TvMediaTrackDialog(
                title = stringResource(R.string.tv_media_audio_title),
                options = trackChoices.audio.map { it.title },
                selectedIndex = trackChoices.audio.indexOf(trackSelection.audio),
                onSelect = { index -> onSelectAudio(trackChoices.audio[index]) },
                onDismiss = { pickerType = null }
            )

            TvTrackPickerType.SUBTITLES -> TvMediaTrackDialog(
                title = stringResource(R.string.tv_media_subtitles_title),
                options = listOf(offLabel) + trackChoices.subtitles.map { it.title },
                selectedIndex = trackChoices.subtitles.indexOf(trackSelection.subtitle) + 1,
                // Index 0 is the "Off" row, the real subtitles follow it.
                onSelect = { index -> onSelectSubtitle(trackChoices.subtitles.getOrNull(index - 1)) },
                onDismiss = { pickerType = null }
            )

            null -> Unit
        }
    }
}

private enum class TvTrackPickerType { AUDIO, SUBTITLES }

