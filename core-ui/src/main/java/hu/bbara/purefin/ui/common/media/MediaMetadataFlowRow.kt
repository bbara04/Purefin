package hu.bbara.purefin.ui.common.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.core.ui.R
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaMetadataFlowRow(
    items: List<String>,
    highlightedItem: String? = null,
    highlightedBackground: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
    highlightedBorder: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
    highlightedTextColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    communityRating: Float? = null,
) {
    FlowRow(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        communityRating?.takeIf { it > 0f }?.let { rating ->
            val value = String.format(Locale.getDefault(), "%.1f", rating)
            val description = stringResource(R.string.details_community_rating, value)
            MediaMetaChip(
                text = value,
                leadingIcon = Icons.Filled.Star,
                modifier = Modifier.clearAndSetSemantics { contentDescription = description }
            )
        }
        items.filter { it.isNotBlank() }.forEach { item ->
            if (item == highlightedItem) {
                MediaMetaChip(
                    text = item,
                    background = highlightedBackground,
                    border = highlightedBorder,
                    textColor = highlightedTextColor
                )
            } else {
                MediaMetaChip(text = item)
            }
        }
    }
}
