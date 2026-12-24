package hu.bbara.purefin.ui.screen.player.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import hu.bbara.purefin.core.player.model.PlayerUiState
import hu.bbara.purefin.core.ui.R

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlayerLoadingErrorEndCardContent(
    uiState: PlayerUiState,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onReplay: () -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier,
    showBufferWhileError: Boolean = false,
    cardPadding: Dp = 16.dp,
    cardSpacing: Dp = 12.dp,
    backgroundAlpha: Float = 0.9f,
    bufferIndicatorSize: Dp = 40.dp,
    headlineStyle: TextStyle = MaterialTheme.typography.bodyLarge
) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier = modifier) {
        AnimatedVisibility(visible = uiState.isBuffering && (showBufferWhileError || uiState.error == null)) {
            ContainedLoadingIndicator(modifier = Modifier.size(bufferIndicatorSize))
        }

        AnimatedVisibility(visible = uiState.error != null) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(scheme.background.copy(alpha = backgroundAlpha))
                    .padding(cardPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(cardSpacing)
            ) {
                Text(
                    text = uiState.error ?: stringResource(R.string.player_card_error),
                    color = scheme.onBackground,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    style = headlineStyle,
                    modifier = Modifier.widthIn(max = 480.dp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onRetry) {
                        Text(stringResource(R.string.player_card_retry))
                    }
                    Button(
                        onClick = onDismissError,
                        colors = ButtonDefaults.buttonColors(containerColor = scheme.surface)
                    ) {
                        Text(stringResource(R.string.player_card_dismiss), color = scheme.onSurface)
                    }
                }
            }
        }

        AnimatedVisibility(visible = uiState.isEnded && uiState.error == null && !uiState.isBuffering) {
            val nextUp = uiState.queue.getOrNull(
                uiState.queue.indexOfFirst { it.isCurrent }
                    .takeIf { it >= 0 }
                    ?.plus(1) ?: -1
            )
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(scheme.background.copy(alpha = backgroundAlpha))
                    .padding(cardPadding),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(cardSpacing)
            ) {
                if (nextUp != null) {
                    Text(
                        text = stringResource(R.string.player_card_up_next),
                        color = scheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = nextUp.title,
                        color = scheme.onBackground,
                        fontWeight = FontWeight.Bold,
                        style = headlineStyle
                    )
                    Button(onClick = onNext) {
                        Text(stringResource(R.string.player_card_play_next))
                    }
                } else {
                    Text(
                        text = stringResource(R.string.player_card_finished),
                        color = scheme.onBackground,
                        style = headlineStyle
                    )
                    Button(onClick = onReplay) {
                        Text(stringResource(R.string.player_card_replay))
                    }
                }
            }
        }
    }
}
