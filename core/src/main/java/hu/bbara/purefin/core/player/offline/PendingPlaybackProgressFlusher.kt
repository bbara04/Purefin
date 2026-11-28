package hu.bbara.purefin.core.player.offline

import hu.bbara.purefin.core.data.MediaMetadataUpdater
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.UserSessionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sends playback positions stored while offline to the server once the user is logged in and
 * the network is online. The server marks the item as played when the position is past its
 * threshold, so no separate watched call is needed.
 */
@Singleton
class PendingPlaybackProgressFlusher @Inject constructor(
    private val pendingPlaybackProgressRepository: PendingPlaybackProgressRepository,
    private val mediaMetadataUpdater: MediaMetadataUpdater,
    private val networkMonitor: NetworkMonitor,
    private val userSessionRepository: UserSessionRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var started = false

    @Synchronized
    fun start() {
        if (started) return
        started = true
        scope.launch {
            combine(
                userSessionRepository.isLoggedIn,
                networkMonitor.isOnline,
            ) { loggedIn, online -> loggedIn && online }
                .distinctUntilChanged()
                .collectLatest { active ->
                    if (active) flush()
                }
        }
    }

    private suspend fun flush() {
        try {
            pendingPlaybackProgressRepository.getAll().forEach { entry ->
                try {
                    mediaMetadataUpdater.updatePlaybackPosition(
                        mediaId = UUID.fromString(entry.itemId),
                        playbackPositionTicks = entry.positionTicks,
                        runtimeTicks = entry.runtimeTicks,
                    )
                    pendingPlaybackProgressRepository.remove(entry)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.tag(TAG).w(e, "Unable to sync offline progress for ${entry.itemId}")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Unable to read pending playback progress")
        }
    }

    private companion object {
        const val TAG = "PendingProgressFlusher"
    }
}
