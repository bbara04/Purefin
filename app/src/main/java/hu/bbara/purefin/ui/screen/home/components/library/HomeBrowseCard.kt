package hu.bbara.purefin.ui.screen.home.components.library

import hu.bbara.purefin.R
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.core.model.EpisodeUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.core.model.MovieUiModel
import hu.bbara.purefin.core.model.SeriesUiModel
import androidx.compose.runtime.remember
import hu.bbara.purefin.ui.common.badge.UnwatchedEpisodeBadge
import hu.bbara.purefin.ui.common.badge.WatchStateBadge
import hu.bbara.purefin.ui.common.card.MediaImageCard
import hu.bbara.purefin.ui.common.media.homeMediaSharedBoundsSource
import hu.bbara.purefin.ui.common.media.rememberHomeMediaSharedBoundsClick
import hu.bbara.purefin.ui.model.MediaAction

@Composable
internal fun HomeBrowseCard(
    uiModel: MediaUiModel,
    sharedBoundsKey: String,
    onMediaSelected: (MediaUiModel) -> Unit,
    onMarkAsWatched: (MediaUiModel, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val onClick = rememberHomeMediaSharedBoundsClick(sharedBoundsKey) {
        onMediaSelected(uiModel)
    }

    val markWatched = stringResource(R.string.browse_mark_watched)
    val markUnwatched = stringResource(R.string.browse_mark_unwatched)
    val popupActions = remember(uiModel, onMarkAsWatched, markWatched, markUnwatched) {
        buildList {
            if (uiModel is MovieUiModel || uiModel is EpisodeUiModel || uiModel is SeriesUiModel) {
                add(MediaAction(name = markWatched) { onMarkAsWatched(uiModel, true) })
                add(MediaAction(name = markUnwatched) { onMarkAsWatched(uiModel, false) })
            }
        }
    }

    MediaImageCard(
        imageUrl = uiModel.primaryImageUrl,
        title = uiModel.primaryText,
        subtitle = uiModel.secondaryText,
        onClick = onClick,
        popupActions = popupActions,
        imageModifier = Modifier.homeMediaSharedBoundsSource(sharedBoundsKey),
        imageAspectRatio = 15f / 16f,
        modifier = modifier.width(188.dp)
    ) {
        when (uiModel) {
            is MovieUiModel, is EpisodeUiModel -> {
                WatchStateBadge(
                    size = 28,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    watched = uiModel.watched,
                )
            }
            is SeriesUiModel -> {
                UnwatchedEpisodeBadge(
                    unwatchedCount = uiModel.unwatchedEpisodeCount,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                )
            }
        }
    }
}
