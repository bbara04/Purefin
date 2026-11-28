package hu.bbara.purefin.ui.common

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import hu.bbara.purefin.R
import hu.bbara.purefin.cast.CastViewModel
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.navigation.LocalNavigationManager
import hu.bbara.purefin.player.PlayerActivity
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Returns a play action for [mediaId]. While a Cast session is connected it starts the item on the
 * receiver and opens the cast controls, otherwise it launches the local player through [launchLocal].
 *
 * [startFromBeginning] casts from position 0, otherwise the Jellyfin resume position is used.
 */
@Composable
fun rememberCastAwarePlay(
    mediaId: UUID?,
    startFromBeginning: Boolean = false,
    launchLocal: (Intent) -> Unit = {},
    viewModel: CastViewModel = hiltViewModel(),
): () -> Unit {
    val context = LocalContext.current
    val navigationManager = LocalNavigationManager.current
    val scope = rememberCoroutineScope()
    val castManager = viewModel.castManager
    val currentLaunchLocal by rememberUpdatedState(launchLocal)
    return remember(mediaId, startFromBeginning) {
        {
            if (mediaId != null) {
                if (castManager.isConnected.value) {
                    scope.launch {
                        if (castManager.cast(mediaId, if (startFromBeginning) 0L else null)) {
                            navigationManager.navigate(Route.CastControlsRoute)
                        } else {
                            Toast.makeText(context, R.string.cast_failed, Toast.LENGTH_SHORT).show()
                        }
                    }
                } else {
                    currentLaunchLocal(playerIntent(context, mediaId))
                }
            }
        }
    }
}

private fun playerIntent(context: Context, mediaId: UUID): Intent =
    Intent(context, PlayerActivity::class.java).putExtra("MEDIA_ID", mediaId.toString())
