package hu.bbara.purefin.ui.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.CastConnected
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import hu.bbara.purefin.R
import hu.bbara.purefin.cast.CastConnectionState
import hu.bbara.purefin.cast.CastViewModel
import hu.bbara.purefin.ui.common.button.GhostIconButton
import hu.bbara.purefin.ui.screen.cast.CastConnectedSheet
import hu.bbara.purefin.ui.screen.cast.CastDevicePickerSheet

/** Cast button styled like the ghost top-bar buttons. Hidden when no Cast device can be used. */
@Composable
fun CastButton(
    modifier: Modifier = Modifier,
    viewModel: CastViewModel = hiltViewModel(),
) {
    val isCastAvailable by viewModel.castManager.isCastAvailable.collectAsStateWithLifecycle()
    val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
    var showSheet by remember { mutableStateOf(false) }
    if (!isCastAvailable) return

    val pulseAlpha by rememberInfiniteTransition(label = "castPulse").animateFloat(
        initialValue = 1f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 700), RepeatMode.Reverse),
        label = "castPulseAlpha",
    )
    val state = connectionState
    GhostIconButton(
        icon = if (state is CastConnectionState.Connected) Icons.Outlined.CastConnected else Icons.Outlined.Cast,
        contentDescription = if (state is CastConnectionState.Connected) {
            stringResource(R.string.cast_button_connected, state.deviceName)
        } else {
            stringResource(R.string.cast_button)
        },
        onClick = { showSheet = true },
        pressShapes = true,
        modifier = modifier.alpha(if (state is CastConnectionState.Connecting) pulseAlpha else 1f),
    )

    if (showSheet) {
        if (state is CastConnectionState.Connected) {
            CastConnectedSheet(onDismiss = { showSheet = false })
        } else {
            CastDevicePickerSheet(onDismiss = { showSheet = false })
        }
    }
}
