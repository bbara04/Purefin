package hu.bbara.purefin.ui.screen.movie.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hu.bbara.purefin.model.Movie
import hu.bbara.purefin.tv.R
import hu.bbara.purefin.ui.common.button.MediaResumeButton
import hu.bbara.purefin.ui.common.media.MediaMetadataFlowRow
import hu.bbara.purefin.ui.common.media.MediaPlaybackSettings
import hu.bbara.purefin.ui.common.media.mediaPlayButtonText
import hu.bbara.purefin.ui.common.media.mediaPlaybackProgress
import hu.bbara.purefin.ui.screen.player.components.TvIconButton

internal const val MoviePlayButtonTag = "movie-play-button"
internal const val MovieFavoriteButtonTag = "movie-favorite-button"
internal const val MoviePlayFromBeginningButtonTag = "movie-play-from-beginning-button"
internal const val MovieWatchedButtonTag = "movie-watched-button"

@Composable
internal fun TvMovieHeroSection(
    movie: Movie,
    onPlay: () -> Unit,
    onSetFavorite: (Boolean) -> Unit,
    playFocusRequester: FocusRequester,
    audioTrack: String,
    subtitles: String,
    modifier: Modifier = Modifier,
    onAudioClick: (() -> Unit)? = null,
    onSubtitlesClick: (() -> Unit)? = null,
    onPlayFromBeginning: () -> Unit = {},
    onMarkAsWatched: (Boolean) -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val mutedStrong = scheme.onSurfaceVariant.copy(alpha = 0.85f)

    Column(
        modifier = modifier
            .padding(top = 24.dp)
            .fillMaxWidth()
    ) {
        Text(
            text = movie.title,
            color = scheme.onBackground,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 28.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        MediaMetadataFlowRow(
            items = listOf(movie.year, movie.rating, movie.runtime, movie.format),
            highlightedItem = movie.format
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (movie.synopsis.isNotBlank()) {
            Text(
                text = stringResource(R.string.tv_media_overview_title),
                color = scheme.onBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = movie.synopsis,
                color = mutedStrong,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.4f)
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        MediaPlaybackSettings(
            backgroundColor = scheme.surfaceContainerHigh,
            foregroundColor = scheme.onBackground,
            audioTrack = audioTrack,
            subtitles = subtitles,
            onAudioClick = onAudioClick,
            onSubtitlesClick = onSubtitlesClick
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaResumeButton(
                text = stringResource(mediaPlayButtonText(movie.progress, movie.watched)),
                progress = mediaPlaybackProgress(movie.progress),
                onClick = onPlay,
                modifier = Modifier
                    .sizeIn(minWidth = 160.dp, maxWidth = 192.dp)
                    .focusRequester(playFocusRequester)
                    .testTag(MoviePlayButtonTag),
                focusedScale = 1.08f,
                focusHaloColor = scheme.primary.copy(alpha = 0.22f),
                focusBorderWidth = 3.dp,
                focusBorderColor = scheme.onBackground,
                overlayBorderWidth = 2.dp,
                overlayBorderColor = scheme.primary.copy(alpha = 0.95f),
                focusable = true,
                height = 40.dp,
                textSize = 13.sp,
                iconSize = 20.dp
            )
            if ((movie.progress ?: 0.0) > 0.0 && !movie.watched) {
                TvIconButton(
                    icon = Icons.Filled.Replay,
                    contentDescription = stringResource(R.string.tv_movie_play_from_beginning),
                    label = stringResource(R.string.tv_movie_play_from_beginning),
                    onClick = onPlayFromBeginning,
                    size = 40,
                    modifier = Modifier.testTag(MoviePlayFromBeginningButtonTag)
                )
            }
            TvIconButton(
                icon = if (movie.watched) Icons.Filled.CheckCircle else Icons.Filled.Check,
                contentDescription = stringResource(
                    if (movie.watched) R.string.tv_media_mark_unwatched else R.string.tv_media_mark_watched
                ),
                onClick = { onMarkAsWatched(!movie.watched) },
                size = 40,
                modifier = Modifier.testTag(MovieWatchedButtonTag)
            )
            TvIconButton(
                icon = if (movie.favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                contentDescription = stringResource(
                    if (movie.favorite) R.string.tv_media_remove_from_favorites else R.string.tv_media_add_to_favorites
                ),
                onClick = { onSetFavorite(!movie.favorite) },
                size = 40,
                modifier = Modifier.testTag(MovieFavoriteButtonTag)
            )
        }
    }
}
