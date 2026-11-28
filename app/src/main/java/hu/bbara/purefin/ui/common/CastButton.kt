package hu.bbara.purefin.ui.common

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.cast.MediaRouteButton
import hu.bbara.purefin.cast.CastViewModel

/** Cast route button styled like the ghost top-bar buttons. Hidden when no Cast device can be used. */
@Composable
fun CastButton(
    modifier: Modifier = Modifier,
    viewModel: CastViewModel = hiltViewModel(),
) {
    val isCastAvailable by viewModel.castManager.isCastAvailable.collectAsStateWithLifecycle()
    if (!isCastAvailable) return
    val scheme = MaterialTheme.colorScheme
    CompositionLocalProvider(LocalContentColor provides scheme.onBackground) {
        MediaRouteButton(
            modifier = modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(scheme.background.copy(alpha = 0.65f))
        )
    }
}
