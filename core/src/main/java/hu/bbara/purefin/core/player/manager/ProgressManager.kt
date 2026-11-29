package hu.bbara.purefin.core.player.manager

import dagger.hilt.android.scopes.ViewModelScoped
import hu.bbara.purefin.core.data.MediaMetadataUpdater
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.PlaybackProgressReporter
import hu.bbara.purefin.core.data.PlaybackReportContext
import hu.bbara.purefin.core.download.MediaDownloadController
import hu.bbara.purefin.core.player.model.MetadataState
import hu.bbara.purefin.core.player.model.PlaybackProgressSnapshot
import hu.bbara.purefin.core.player.model.PlaybackStateSnapshot
import hu.bbara.purefin.core.player.offline.PendingPlaybackProgressRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

@ViewModelScoped
class ProgressManager @Inject constructor(
    private val playbackProgressReporter: PlaybackProgressReporter,
    private val mediaMetadataUpdater: MediaMetadataUpdater,
    private val pendingPlaybackProgressRepository: PendingPlaybackProgressRepository,
    private val mediaDownloadController: MediaDownloadController,
    private val networkMonitor: NetworkMonitor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    private var activeItemId: UUID? = null
    private var activePlaybackReportContext: PlaybackReportContext? = null
    private var lastPositionMs: Long = 0L
    private var lastDurationMs: Long = 0L
    private var isPaused: Boolean = false

    fun bind(
        playbackState: StateFlow<PlaybackStateSnapshot>,
        progress: StateFlow<PlaybackProgressSnapshot>,
        metadata: StateFlow<MetadataState>
    ) {
        scope.launch {
            combine(playbackState, progress, metadata) { state, prog, meta ->
                Triple(state, prog, meta)
            }.collect { (state, prog, meta) ->
                isPaused = !state.isPlaying
                val mediaId = meta.mediaId?.let { runCatching { UUID.fromString(it) }.getOrNull() }
                val nextPlaybackReportContext = meta.playbackReportContext

                if (activeItemId != null && (mediaId != activeItemId || state.isEnded)) {
                    stopSession()
                }

                lastPositionMs = prog.positionMs
                lastDurationMs = prog.durationMs

                if (activeItemId == null && mediaId != null && !state.isEnded) {
                    startSession(mediaId, prog.positionMs, nextPlaybackReportContext)
                } else if (activeItemId == mediaId) {
                    activePlaybackReportContext = nextPlaybackReportContext
                }
            }
        }
    }

    private fun startSession(itemId: UUID, positionMs: Long, reportContext: PlaybackReportContext?) {
        activeItemId = itemId
        activePlaybackReportContext = reportContext
        report(itemId, positionMs, reportContext = reportContext, isStart = true)
        progressJob = scope.launch {
            while (isActive) {
                delay(5000)
                report(itemId, lastPositionMs, reportContext = activePlaybackReportContext, isPaused = isPaused)
                scope.launch(Dispatchers.IO) {
                    try {
                        mediaMetadataUpdater.updateWatchProgress(itemId, lastPositionMs, lastDurationMs)
                    } catch (e: Exception) {
                        Timber.tag(TAG).e(e, "Local cache update failed")
                    }
                }
            }
        }
    }

    private fun stopSession() {
        progressJob?.cancel()
        activeItemId?.let { itemId ->
            report(itemId, lastPositionMs, reportContext = activePlaybackReportContext, isStop = true)
            scope.launch(Dispatchers.IO) {
                try {
                    mediaMetadataUpdater.updateWatchProgress(itemId, lastPositionMs, lastDurationMs)
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "Local cache update failed")
                }
            }
        }
        activeItemId = null
        activePlaybackReportContext = null
    }

    private fun report(
        itemId: UUID,
        positionMs: Long,
        reportContext: PlaybackReportContext?,
        isPaused: Boolean = false,
        isStart: Boolean = false,
        isStop: Boolean = false
    ) {
        val ticks = positionMs * 10_000
        val runtimeTicks = lastDurationMs * 10_000
        scope.launch(Dispatchers.IO) {
            try {
                if (reportContext == null) {
                    return@launch
                }
                if (!networkMonitor.isOnline.first()) {
                    // Skip the network call so every report does not wait for a timeout; the start report has nothing worth queueing.
                    if (!isStart) savePendingProgress(itemId, ticks, runtimeTicks)
                    return@launch
                }
                when {
                    isStart -> playbackProgressReporter.reportPlaybackStart(itemId, ticks, reportContext)
                    isStop -> {
                        playbackProgressReporter.reportPlaybackStopped(itemId, ticks, reportContext)
                        syncSmartDownloads(itemId)
                    }
                    else -> playbackProgressReporter.reportPlaybackProgress(itemId, ticks, isPaused, reportContext)
                }
                Timber.tag(TAG).d("${if (isStart) "Start" else if (isStop) "Stop" else "Progress"}: $itemId at ${positionMs}ms, paused=$isPaused")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Report failed")
                savePendingProgress(itemId, ticks, runtimeTicks)
            }
        }
    }

    /** Runs outside the player scope so closing the player does not cancel the sync. */
    private fun syncSmartDownloads(itemId: UUID) {
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                mediaDownloadController.syncSmartDownloadsForEpisode(itemId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Smart download sync after playback failed")
            }
        }
    }

    private suspend fun savePendingProgress(itemId: UUID, positionTicks: Long, runtimeTicks: Long) {
        if (runtimeTicks <= 0L) return
        try {
            pendingPlaybackProgressRepository.upsert(itemId, positionTicks, runtimeTicks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Saving pending progress failed")
        }
    }

    fun release() {
        progressJob?.cancel()
        activeItemId?.let { itemId ->
            val ticks = lastPositionMs * 10_000
            val posMs = lastPositionMs
            val durMs = lastDurationMs
            val reportContext = activePlaybackReportContext
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    reportContext?.let {
                        try {
                            if (!networkMonitor.isOnline.first()) {
                                savePendingProgress(itemId, ticks, durMs * 10_000)
                                return@let
                            }
                            playbackProgressReporter.reportPlaybackStopped(itemId, ticks, it)
                            syncSmartDownloads(itemId)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Timber.tag(TAG).e(e, "Report failed")
                            savePendingProgress(itemId, ticks, durMs * 10_000)
                        }
                    }
                    mediaMetadataUpdater.updateWatchProgress(itemId, posMs, durMs)
                    Timber.tag(TAG).d("Stop: $itemId at ${posMs}ms")
                } catch (e: Exception) {
                    Timber.tag(TAG).e(e, "Report failed")
                }
            }
        }
        scope.cancel()
    }

    private companion object {
        const val TAG = "ProgressManager"
    }
}
