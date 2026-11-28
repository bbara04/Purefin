package hu.bbara.purefin.ui.screen.home.components.featured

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
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return

    val carouselState = rememberCarouselState { items.size }

    HorizontalMultiBrowseCarousel(
        state = carouselState,
        preferredItemWidth = 320.dp,
        itemSpacing = 12.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .testTag(HomeFeaturedPagerTag)
    ) { page ->
        val item = items[page]
        SuggestionCard(
            item = item,
            sharedBoundsKey = homeMediaSharedBoundsKey("suggestion-$page", item.id),
            onClick = { onItemOpen(item) },
            modifier = Modifier
                .testTag("$HomeFeaturedItemTagPrefix$page")
                .maskClip(MaterialTheme.shapes.extraLarge)
        )
    }
}

internal const val HomeFeaturedPagerTag = "home-featured-pager"
internal const val HomeFeaturedItemTagPrefix = "home-featured-item-"
