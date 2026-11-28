package hu.bbara.purefin.ui.screen.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.core.model.LibraryUiModel
import hu.bbara.purefin.core.model.MediaUiModel
import hu.bbara.purefin.core.model.MovieUiModel
import hu.bbara.purefin.tv.R
import hu.bbara.purefin.ui.common.TvErrorState
import hu.bbara.purefin.ui.common.rememberSettledEmpty
import hu.bbara.purefin.ui.screen.home.components.TvFocusedItemHero
import hu.bbara.purefin.ui.screen.home.components.TvHomeContent
import hu.bbara.purefin.ui.screen.home.components.TvHomeHeroBackdrop
import hu.bbara.purefin.ui.screen.waiting.PurefinWaitingScreen
import java.util.UUID

@Composable
fun TvHomeScreen(
    libraries: List<LibraryUiModel>,
    libraryContent: Map<UUID, List<MediaUiModel>>,
    continueWatching: List<MediaUiModel>,
    nextUp: List<MediaUiModel>,
    onMediaSelected: (MediaUiModel) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val focusedMediaUiModel = remember { mutableStateOf<MediaUiModel>(MovieUiModel.createPlaceholder()) }

    val isEmpty = libraries.isEmpty() && continueWatching.isEmpty() && nextUp.isEmpty()
    val showEmptyState = rememberSettledEmpty(isEmpty)

    Surface(
        modifier = modifier.fillMaxSize(),
        color = scheme.background
    ) {
        if (showEmptyState) {
            TvErrorState(
                message = stringResource(R.string.tv_home_empty_message),
                onRetry = onRefresh,
                retryLabel = stringResource(R.string.tv_home_refresh_button)
            )
            return@Surface
        }
        if (isEmpty) {
            PurefinWaitingScreen()
            return@Surface
        }
        Box(modifier = Modifier.fillMaxSize()) {
            TvHomeHeroBackdrop(
                backdropImageUrl = focusedMediaUiModel.value.backdropImageUrl
            )
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                TvFocusedItemHero(
                    item = focusedMediaUiModel.value
                )
                TvHomeContent(
                    libraries = libraries,
                    libraryContent = libraryContent,
                    continueWatching = continueWatching,
                    nextUp = nextUp,
                    onMediaFocused = {
                        focusedMediaUiModel.value = it
                    },
                    onMediaSelected = onMediaSelected,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )
            }
        }
    }
}
