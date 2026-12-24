package hu.bbara.purefin.ui.screen.home.components.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.R
import hu.bbara.purefin.core.data.SeerrMedia
import hu.bbara.purefin.core.data.SeerrStatus
import hu.bbara.purefin.core.feature.search.SeerrRequestState
import hu.bbara.purefin.model.MediaKind
import hu.bbara.purefin.ui.common.seerr.seerrErrorMessage
import hu.bbara.purefin.ui.common.seerr.seerrStatusLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeerrRequestSheet(
    state: SeerrRequestState,
    onDismiss: () -> Unit,
    onToggleSeason: (Int) -> Unit,
    onToggleAllSeasons: () -> Unit,
    onRequest: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // Keeps the content on screen while the sheet is animating out.
    var shownState by remember { mutableStateOf(state) }

    LaunchedEffect(state) {
        if (state.media != null) {
            shownState = state
        } else if (shownState.media != null) {
            try {
                sheetState.hide()
            } finally {
                shownState = state
            }
        }
    }

    val media = shownState.media ?: return

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp)
        ) {
            SeerrMediaDetails(
                media = media,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            if (media.type == MediaKind.SERIES) {
                Spacer(modifier = Modifier.size(16.dp))
                SeerrSeasonList(
                    state = shownState,
                    onToggleSeason = onToggleSeason,
                    onToggleAllSeasons = onToggleAllSeasons
                )
            }
            shownState.requestError?.let {
                Text(
                    text = seerrErrorMessage(it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 24.dp, top = 16.dp, end = 24.dp)
                )
            }
            SeerrRequestButton(
                media = media,
                selectedSeasonCount = shownState.selectedSeasons.size,
                isRequesting = shownState.isRequesting,
                onClick = onRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 16.dp, end = 24.dp)
            )
        }
    }
}

@Composable
private fun SeerrMediaDetails(
    media: SeerrMedia,
    modifier: Modifier = Modifier
) {
    val type = stringResource(
        if (media.type == MediaKind.SERIES) R.string.seerr_type_series else R.string.seerr_type_movie
    )
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Text(
            text = media.title,
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = media.year?.let { stringResource(R.string.seerr_subtitle, type, it) } ?: type,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        media.overview?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun SeerrSeasonList(
    state: SeerrRequestState,
    onToggleSeason: (Int) -> Unit,
    onToggleAllSeasons: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        val error = state.seasonsError
        when {
            state.isLoadingSeasons -> CircularProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .wrapContentWidth()
            )

            error != null -> Text(
                text = seerrErrorMessage(error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(horizontal = 24.dp)
            )

            else -> {
                val selectable = state.seasons.filter { it.status == SeerrStatus.NOT_REQUESTED }
                SeerrSeasonItem(
                    title = stringResource(R.string.seerr_all_seasons),
                    supportingText = null,
                    checked = selectable.isNotEmpty() &&
                        selectable.all { it.number in state.selectedSeasons },
                    enabled = selectable.isNotEmpty() && !state.isRequesting,
                    onToggle = onToggleAllSeasons
                )
                state.seasons.forEach { season ->
                    val episodes = pluralStringResource(
                        R.plurals.series_episode_count,
                        season.episodeCount,
                        season.episodeCount
                    )
                    val status = seerrStatusLabel(season.status)
                    SeerrSeasonItem(
                        title = season.name,
                        supportingText = status?.let {
                            stringResource(R.string.seerr_subtitle, episodes, it)
                        } ?: episodes,
                        checked = season.number in state.selectedSeasons,
                        enabled = season.status == SeerrStatus.NOT_REQUESTED && !state.isRequesting,
                        onToggle = { onToggleSeason(season.number) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SeerrSeasonItem(
    title: String,
    supportingText: String?,
    checked: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    ListItem(
        headlineContent = { Text(text = title) },
        supportingContent = supportingText?.let { { Text(text = it) } },
        leadingContent = {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled
            )
        },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = modifier
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = { onToggle() }
            )
            .padding(horizontal = 8.dp)
    )
}

@Composable
private fun SeerrRequestButton(
    media: SeerrMedia,
    selectedSeasonCount: Int,
    isRequesting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSeries = media.type == MediaKind.SERIES
    val isRequestedMovie = !isSeries && media.status == SeerrStatus.REQUESTED
    Button(
        onClick = onClick,
        enabled = !isRequesting && !isRequestedMovie && (!isSeries || selectedSeasonCount > 0),
        modifier = modifier
    ) {
        if (isRequesting) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(ButtonDefaults.IconSize)
            )
            Spacer(modifier = Modifier.width(ButtonDefaults.IconSpacing))
        }
        Text(
            text = when {
                isRequestedMovie -> stringResource(R.string.seerr_status_requested)
                isSeries && selectedSeasonCount > 0 -> pluralStringResource(
                    R.plurals.seerr_request_seasons,
                    selectedSeasonCount,
                    selectedSeasonCount
                )

                else -> stringResource(R.string.seerr_request)
            }
        )
    }
}
