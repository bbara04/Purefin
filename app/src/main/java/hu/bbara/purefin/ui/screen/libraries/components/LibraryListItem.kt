package hu.bbara.purefin.ui.screen.libraries.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import hu.bbara.purefin.R
import hu.bbara.purefin.model.LibraryKind
import hu.bbara.purefin.ui.common.card.MediaImageCard
import hu.bbara.purefin.core.model.LibraryUiModel

@Composable
fun LibraryListItem(
    uiModel: LibraryUiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isSeries = uiModel.type == LibraryKind.SERIES
    val count = pluralStringResource(
        if (isSeries) R.plurals.browse_series_count else R.plurals.browse_movie_count,
        uiModel.size,
        uiModel.size
    )
    MediaImageCard(
        imageUrl = uiModel.posterUrl,
        title = uiModel.name,
        subtitle = count,
        onClick = onClick,
        fallbackIcon = if (isSeries) Icons.Outlined.Tv else Icons.Outlined.Movie,
        modifier = modifier
    )
}
