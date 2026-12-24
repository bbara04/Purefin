package hu.bbara.purefin.ui.common.card

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.ui.common.badge.UnwatchedEpisodeBadge
import hu.bbara.purefin.ui.common.badge.WatchStateBadge
import hu.bbara.purefin.ui.common.bar.MediaProgressBar
import hu.bbara.purefin.ui.model.MediaAction

/** Smallest column width of poster grids: three columns on a phone, more on wider windows. */
val PosterGridMinCellWidth = 96.dp

/** A non-lazy grid with the same column width rule as the lazy poster grids, for use inside a scrolling column. */
@Composable
fun <T> PosterRows(
    items: List<T>,
    modifier: Modifier = Modifier,
    itemContent: @Composable (index: Int, item: T, modifier: Modifier) -> Unit
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val spacing = 8.dp
        val columns = ((maxWidth + spacing) / (PosterGridMinCellWidth + spacing)).toInt().coerceAtLeast(1)
        Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
            items.chunked(columns).forEachIndexed { rowIndex, rowItems ->
                Row(horizontalArrangement = Arrangement.spacedBy(spacing)) {
                    rowItems.forEachIndexed { columnIndex, item ->
                        itemContent(rowIndex * columns + columnIndex, item, Modifier.weight(1f))
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** The 2:3 poster card of the library and search grids. */
@Composable
fun PosterGridCard(
    imageUrl: String?,
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    watched: Boolean = false,
    unwatchedCount: Int = 0,
    progress: Float? = null,
    popupActions: List<MediaAction> = emptyList(),
    imageOverlay: @Composable BoxScope.() -> Unit = {}
) {
    MediaImageCard(
        imageUrl = imageUrl,
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = modifier,
        popupActions = popupActions,
        showActionsButton = false,
        imageAspectRatio = 2f / 3f,
        titleStyle = MaterialTheme.typography.labelLarge,
        titleMaxLines = 2,
        textPadding = PaddingValues(8.dp)
    ) {
        val badgeModifier = Modifier
            .align(Alignment.TopEnd)
            .padding(6.dp)
        if (watched) {
            WatchStateBadge(watched = true, modifier = badgeModifier)
        } else if (unwatchedCount > 0) {
            UnwatchedEpisodeBadge(
                unwatchedCount = unwatchedCount,
                foregroundColor = MaterialTheme.colorScheme.onPrimary,
                backgroundColor = MaterialTheme.colorScheme.primary,
                modifier = badgeModifier
            )
        }
        if (progress != null && progress > 0f && !watched) {
            MediaProgressBar(
                progress = progress.coerceAtMost(1f),
                foregroundColor = MaterialTheme.colorScheme.primary,
                backgroundColor = Color.White.copy(alpha = 0.24f),
                modifier = Modifier.align(Alignment.BottomStart)
            )
        }
        imageOverlay()
    }
}
