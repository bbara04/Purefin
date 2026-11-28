package hu.bbara.purefin.data.jellyfin.websocket

import hu.bbara.purefin.core.data.LocalMediaRepository
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import hu.bbara.purefin.model.Media
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import org.jellyfin.sdk.api.sockets.subscribe
import org.jellyfin.sdk.model.api.UserDataChangedMessage
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton


@Singleton
class JellyfinWebSocketService @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val userSessionRepository: UserSessionRepository,
    private val networkMonitor: NetworkMonitor,
    private val localMediaRepository: LocalMediaRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    init {
        scope.launch {
            combine(
                userSessionRepository.isLoggedIn,
                networkMonitor.isOnline,
                userSessionRepository.serverUrl,
                userSessionRepository.userId,
            ) { loggedIn, online, serverUrl, userId ->
                // Keyed by server + user so an account switch re-subscribes on the new session.
                if (loggedIn && online) serverUrl to userId else null
            }
                .distinctUntilChanged()
                // collectLatest cancels the previous body on every new active
                // value, so a logout / connectivity flap really tears down the
                // in-flight subscription instead of leaving it running.
                .collectLatest { active ->
                    if (active == null) return@collectLatest
                    while (currentCoroutineContext().isActive) {
                        try {
                            listenForUserDataChanges()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (error: Exception) {
                            Timber.tag(TAG).w(error, "UserDataChanged subscription ended, retrying")
                        }
                        if (!currentCoroutineContext().isActive) break
                        delay(5000L)
                    }
                }
        }
    }

    private suspend fun listenForUserDataChanges() = coroutineScope {
        val pendingIds = Channel<UUID>(Channel.UNLIMITED)
        val reloader = launch { reloadBatches(pendingIds) }
        try {
            jellyfinApiClient.api.webSocket
                .subscribe<UserDataChangedMessage>()
                .collect { message ->
                    val info = message.data ?: return@collect
                    info.userDataList.forEach { pendingIds.send(it.itemId) }
                }
        } finally {
            reloader.cancel()
        }
    }

    private suspend fun reloadBatches(pendingIds: Channel<UUID>) {
        val limiter = Semaphore(MAX_CONCURRENT_RELOADS)
        while (true) {
            val batch = linkedSetOf(pendingIds.receive())
            delay(DEBOUNCE_MS)
            while (true) {
                batch.add(pendingIds.tryReceive().getOrNull() ?: break)
            }
            coroutineScope {
                for (itemId in batch) {
                    launch {
                        limiter.withPermit {
                            try {
                                reload(itemId)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (error: Exception) {
                                Timber.tag(TAG).w(error, "Failed to reload $itemId")
                            }
                        }
                    }
                }
            }
        }
    }

    private suspend fun reload(itemId: UUID) {
        when (val media = localMediaRepository.getTypeById(itemId)) {
            is Media.MovieMedia -> localMediaRepository.loadMovie(media.id)
            is Media.EpisodeMedia -> localMediaRepository.loadEpisode(media.id)
            is Media.SeriesMedia -> localMediaRepository.loadSeries(media.id)
            else -> {}
        }
    }

    private companion object {
        const val TAG = "JellyfinWebSocket"
        const val DEBOUNCE_MS = 500L
        const val MAX_CONCURRENT_RELOADS = 4
    }
}
