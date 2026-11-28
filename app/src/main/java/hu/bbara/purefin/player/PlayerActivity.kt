package hu.bbara.purefin.player

import android.app.PictureInPictureParams
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.Player
import androidx.media3.session.MediaSession
import dagger.hilt.android.AndroidEntryPoint
import hu.bbara.purefin.R
import hu.bbara.purefin.cast.CastManager
import hu.bbara.purefin.core.data.HomeRepository
import hu.bbara.purefin.core.navigation.NavigationManager
import hu.bbara.purefin.core.navigation.Route
import hu.bbara.purefin.core.player.viewmodel.PlayerViewModel
import hu.bbara.purefin.ui.screen.player.PlayerScreen
import hu.bbara.purefin.ui.theme.AppTheme
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class PlayerActivity : ComponentActivity() {
    private val viewModel: PlayerViewModel by viewModels()

    @Inject
    lateinit var homeRepository: HomeRepository

    @Inject
    lateinit var castManager: CastManager

    @Inject
    lateinit var navigationManager: NavigationManager

    private var mediaSession: MediaSession? = null
    private var isInPipMode by mutableStateOf(false)

    private val pictureInPictureListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.containsAny(Player.EVENT_IS_PLAYING_CHANGED, Player.EVENT_VIDEO_SIZE_CHANGED)) {
                setPictureInPictureParams(buildPictureInPictureParams())
            }
        }
    }

    companion object {
        const val EXTRA_LAST_MEDIA_ID = "LAST_MEDIA_ID"
        const val EXTRA_START_POSITION_MS = "START_POSITION_MS"
        private val MIN_PIP_ASPECT_RATIO = Rational(100, 239)
        private val MAX_PIP_ASPECT_RATIO = Rational(239, 100)
    }

    override fun finish() {
        lifecycleScope.launch { homeRepository.refreshHomeData() }
        viewModel.currentMediaId()?.let { id ->
            setResult(RESULT_OK, Intent().putExtra(EXTRA_LAST_MEDIA_ID, id.toString()))
        }
        super.finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enterImmersiveMode()

        // The media session provides the play/pause controls of the PiP window.
        mediaSession = MediaSession.Builder(this, viewModel.player).build()
        viewModel.player.addListener(pictureInPictureListener)
        setPictureInPictureParams(buildPictureInPictureParams())

        observeCastConnection()

        setContent {
            AppTheme(darkTheme = true) {
                val viewModel = hiltViewModel<PlayerViewModel>()
                val uiState = viewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(uiState.value.isPlaying) {
                    if (uiState.value.isPlaying) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                }

                PlayerScreen(
                    viewModel = viewModel,
                    isInPictureInPictureMode = isInPipMode,
                    onBack = { finish() }
                )
            }
        }
    }

    /** Moves playback to the Cast receiver when a session gets connected while playing locally. */
    private fun observeCastConnection() {
        lifecycleScope.launch {
            var wasConnected = castManager.isConnected.value
            castManager.isConnected.collect { connected ->
                if (connected && !wasConnected) handOffToCast()
                wasConnected = connected
            }
        }
    }

    private suspend fun handOffToCast() {
        val mediaId = viewModel.currentMediaId() ?: return
        val player = viewModel.player
        val positionMs = player.currentPosition.coerceAtLeast(0L)
        val wasPlaying = player.playWhenReady
        viewModel.pausePlayback()
        if (castManager.cast(mediaId, positionMs)) {
            navigationManager.navigate(Route.CastControlsRoute)
            finish()
        } else {
            Toast.makeText(this, R.string.cast_failed, Toast.LENGTH_SHORT).show()
            if (wasPlaying) player.play()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // From Android 12 the system enters PiP automatically, see setAutoEnterEnabled.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && viewModel.player.isPlaying) {
            enterPictureInPictureMode(buildPictureInPictureParams())
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipMode = isInPictureInPictureMode
        if (!isInPictureInPictureMode && lifecycle.currentState == Lifecycle.State.CREATED) {
            // The user dismissed the PiP window.
            finish()
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.pausePlayback()
        }
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
    }

    override fun onDestroy() {
        viewModel.player.removeListener(pictureInPictureListener)
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    private fun buildPictureInPictureParams(): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        val videoSize = viewModel.player.videoSize
        if (videoSize.width > 0 && videoSize.height > 0) {
            val aspectRatio = Rational(
                (videoSize.width * videoSize.pixelWidthHeightRatio).roundToInt(),
                videoSize.height
            )
            builder.setAspectRatio(aspectRatio.coerceIn(MIN_PIP_ASPECT_RATIO, MAX_PIP_ASPECT_RATIO))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(viewModel.player.isPlaying)
        }
        return builder.build()
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}
