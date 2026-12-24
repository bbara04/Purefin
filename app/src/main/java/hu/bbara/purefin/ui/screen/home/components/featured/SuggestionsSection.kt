package hu.bbara.purefin.ui.screen.home.components.featured

import java.util.UUID
import hu.bbara.purefin.R
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.ui.common.media.homeMediaSharedBoundsKey
import hu.bbara.purefin.core.model.MediaUiModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SuggestionsSection(
    items: List<MediaUiModel>,
    onItemOpen: (MediaUiModel) -> Unit,
    resolvePlayableId: suspend (MediaUiModel) -> UUID?,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val carouselState = rememberCarouselState { items.size }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.fillMaxWidth()
    ) {
    HorizontalMultiBrowseCarousel(
        state = carouselState,
        preferredItemWidth = 320.dp,
        itemSpacing = 12.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .testTag(HomeFeaturedPagerTag)
    ) { page ->
        val item = items[page]
        val playableId by produceState<UUID?>(initialValue = null, item.id) {
            value = resolvePlayableId(item)
        }
        SuggestionCard(
            item = item,
            sharedBoundsKey = homeMediaSharedBoundsKey("suggestion-$page", item.id),
            onClick = { onItemOpen(item) },
            playableId = playableId,
            modifier = Modifier
                .testTag("$HomeFeaturedItemTagPrefix$page")
                .maskClip(MaterialTheme.shapes.extraLarge),
            // Fades the text out while the carousel masks the card down to its peeking size.
            contentAlpha = {
                val halfWidth = carouselItemDrawInfo.maxSize / 2f
                if (halfWidth > 0f) ((carouselItemDrawInfo.size - halfWidth) / halfWidth).coerceIn(0f, 1f) else 1f
            }
        )
    }
        if (items.size > 1) {
            PageIndicator(pageCount = items.size, currentPage = carouselState.currentItem)
        }
    }
}

@Composable
private fun PageIndicator(
    pageCount: Int,
    currentPage: Int
) {
    val description = stringResource(R.string.browse_page_position, currentPage + 1, pageCount)
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        repeat(pageCount) { page ->
            val selected = page == currentPage
            Spacer(
                modifier = Modifier
                    .size(width = if (selected) 18.dp else 6.dp, height = 6.dp)
                    .clip(CircleShape)
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.outlineVariant
                    )
            )
        }
    }
}

internal const val HomeFeaturedPagerTag = "home-featured-pager"
internal const val HomeFeaturedItemTagPrefix = "home-featured-item-"
