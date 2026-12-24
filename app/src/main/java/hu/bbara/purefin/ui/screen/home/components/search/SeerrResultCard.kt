package hu.bbara.purefin.ui.screen.home.components.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R
import hu.bbara.purefin.core.data.SeerrMedia
import hu.bbara.purefin.model.MediaKind
import hu.bbara.purefin.ui.common.card.PosterGridCard
import hu.bbara.purefin.ui.common.seerr.seerrStatusLabel

@Composable
internal fun SeerrResultCard(
    item: SeerrMedia,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val type = stringResource(
        if (item.type == MediaKind.SERIES) R.string.seerr_type_series else R.string.seerr_type_movie
    )
    val status = seerrStatusLabel(item.status)
    val year = item.year
    PosterGridCard(
        imageUrl = item.posterUrl,
        title = item.title,
        subtitle = when {
            status != null -> stringResource(R.string.seerr_subtitle, status, type)
            year != null -> stringResource(R.string.seerr_subtitle, type, year)
            else -> type
        },
        onClick = onClick,
        modifier = modifier
    )
}
