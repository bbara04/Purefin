package hu.bbara.purefin.ui.screen.home.components.featured

import java.util.UUID
import hu.bbara.purefin.ui.common.rememberCastAwarePlay
import hu.bbara.purefin.R
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Icon
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Button
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.ui.common.bar.MediaProgressBar
import hu.bbara.purefin.ui.common.image.PurefinAsyncImage
import hu.bbara.purefin.ui.common.media.homeMediaSharedBoundsSource
import hu.bbara.purefin.ui.common.media.rememberHomeMediaSharedBoundsClick
import hu.bbara.purefin.core.model.MediaUiModel

@Composable
internal fun SuggestionCard(
    item: MediaUiModel,
    sharedBoundsKey: String,
    onClick: () -> Unit,
    playableId: UUID?,
    modifier: Modifier = Modifier,
    contentAlpha: () -> Float = { 1f }
) {
    val scheme = MaterialTheme.colorScheme
    val description = item.description.trim()
    val onCardClick = rememberHomeMediaSharedBoundsClick(
        sharedBoundsKey = sharedBoundsKey,
        onClick = onClick
    )

    val context = LocalContext.current
    val onPlay = rememberCastAwarePlay(mediaId = playableId, launchLocal = { context.startActivity(it) })

    ElevatedCard(
        onClick = onCardClick,
        colors = CardDefaults.elevatedCardColors(containerColor = scheme.surfaceContainerLow),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .homeMediaSharedBoundsSource(sharedBoundsKey)
                .fillMaxSize()
        ) {
            PurefinAsyncImage(
                model = item.primaryImageUrl,
                contentDescription = item.primaryText,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.44f),
                                Color.Black.copy(alpha = 0.44f),
                                Color.Black.copy(alpha = 0.80f)
                            )
                        )
                    )
                )
            Column(
                verticalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = contentAlpha() }
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = item.primaryText,
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.secondaryText,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                }
                if (playableId != null) {
                    Button(
                        onClick = onPlay,
                        contentPadding = ButtonDefaults.ButtonWithIconContentPadding
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                        Text(stringResource(R.string.browse_play))
                    }
                }
            }
            if (item.progress != null && item.progress!! > 0f) {
                MediaProgressBar(
                    progress = item.progress!!.coerceIn(0f, 1f),
                    foregroundColor = scheme.primary,
                    backgroundColor = Color.White.copy(alpha = 0.26f),
                    modifier = Modifier.align(Alignment.BottomStart)
                        .padding(bottom = 6.dp, start = 6.dp, end = 6.dp)
                )
            }
        }
    }
}
