package hu.bbara.purefin.ui.screen.home.components.search

import androidx.compose.ui.res.stringResource
import hu.bbara.purefin.R
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import hu.bbara.purefin.core.feature.search.SearchResult
import hu.bbara.purefin.model.MediaKind
import hu.bbara.purefin.ui.common.card.PosterGridCard

@Composable
internal fun SearchResultCard(
    item: SearchResult,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val typeLabel = stringResource(
        when (item.type) {
            MediaKind.MOVIE -> R.string.browse_type_movie
            MediaKind.SERIES -> R.string.browse_type_series
            else -> R.string.browse_type_title
        }
    )
    PosterGridCard(
        imageUrl = item.posterUrl,
        title = item.title,
        subtitle = item.year.ifBlank { typeLabel },
        watched = item.watched,
        unwatchedCount = item.unwatchedCount,
        progress = item.progress,
        onClick = onClick,
        modifier = modifier
    )
}
