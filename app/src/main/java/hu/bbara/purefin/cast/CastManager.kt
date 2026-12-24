package hu.bbara.purefin.cast

import android.content.Context
import androidx.mediarouter.media.MediaRouteSelector
import androidx.mediarouter.media.MediaRouter
import com.google.android.gms.cast.Cast
import com.google.android.gms.cast.CastMediaControlIntent
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.MediaSeekOptions
import com.google.android.gms.cast.MediaStatus
import com.google.android.gms.cast.MediaTrack
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.cast.framework.media.RemoteMediaClient
import com.google.android.gms.common.images.WebImage
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.R
import hu.bbara.purefin.core.data.CastMedia
import hu.bbara.purefin.core.data.CastMediaRepository
import hu.bbara.purefin.core.data.MediaMetadataUpdater
import hu.bbara.purefin.core.data.PlaybackProgressReporter
import hu.bbara.purefin.core.download.MediaDownloadController
import hu.bbara.purefin.core.player.offline.PendingPlaybackProgressRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.json.JSONObject
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * App-scoped Google Cast controller. It talks to the receiver through [RemoteMediaClient] and
 * reports playback to Jellyfin, independently of the local ExoPlayer based player.
 */
@Singleton
class CastManager @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val castMediaRepository: CastMediaRepository,
    private val playbackProgressReporter: PlaybackProgressReporter,
    private val mediaMetadataUpdater: MediaMetadataUpdater,
    private val pendingPlaybackProgressRepository: PendingPlaybackProgressRepository,
    private val mediaDownloadController: MediaDownloadController,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var castContext: CastContext? = null
    private var remoteMediaClient: RemoteMediaClient? = null
    private var progressJob: Job? = null
    private var activeMedia: CastMedia? = null
    private var lastPositionMs: Long = 0L
    private var lastDurationMs: Long = 0L

    private val _isCastAvailable = MutableStateFlow(false)
    val isCastAvailable: StateFlow<Boolean> = _isCastAvailable.asStateFlow()

    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _deviceName = MutableStateFlow<String?>(null)
    val deviceName: StateFlow<String?> = _deviceName.asStateFlow()

    private val _castState = MutableStateFlow(CastPlaybackState())
    val castState: StateFlow<CastPlaybackState> = _castState.asStateFlow()

    private val _sessionEnded = MutableStateFlow<CastSessionEnd?>(null)

    /** The last session end that has not been handled yet; call [consumeSessionEnd] once it is. */
    val sessionEnded: StateFlow<CastSessionEnd?> = _sessionEnded.asStateFlow()

    private val _connectionState = MutableStateFlow<CastConnectionState>(CastConnectionState.Disconnected)
    val connectionState: StateFlow<CastConnectionState> = _connectionState.asStateFlow()

    private val _devices = MutableStateFlow<List<CastDevice>>(emptyList())

    /** Cast receivers found on the network while discovery is running (see [startDiscovery]). */
    val devices: StateFlow<List<CastDevice>> = _devices.asStateFlow()

    private val _volume = MutableStateFlow(0f)

    /** Receiver volume in the 0..1 range. */
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private var mediaRouter: MediaRouter? = null
    private var discoveryClients = 0
    private var castSession: CastSession? = null
    private val routeSelector = MediaRouteSelector.Builder()
        .addControlCategory(CastMediaControlIntent.categoryForCast(CAST_RECEIVER_APP_ID))
        .build()

    private val routerCallback = object : MediaRouter.Callback() {
        override fun onRouteAdded(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshDevices()
        override fun onRouteRemoved(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshDevices()
        override fun onRouteChanged(router: MediaRouter, route: MediaRouter.RouteInfo) = refreshDevices()
        override fun onRouteSelected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refreshDevices()
        override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo, reason: Int) = refreshDevices()
    }

    private val volumeListener = object : Cast.Listener() {
        override fun onVolumeChanged() {
            castSession?.let { _volume.value = it.volume.toFloat().coerceIn(0f, 1f) }
        }
    }

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) = onSessionConnected(session)
        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = onSessionConnected(session)
        override fun onSessionEnding(session: CastSession) = Unit
        override fun onSessionEnded(session: CastSession, error: Int) = onSessionDisconnected()
        override fun onSessionSuspended(session: CastSession, reason: Int) = Unit
        override fun onSessionStarting(session: CastSession) = onSessionConnecting(session)
        override fun onSessionStartFailed(session: CastSession, error: Int) = onSessionDisconnected()
        override fun onSessionResuming(session: CastSession, sessionId: String) = onSessionConnecting(session)
        override fun onSessionResumeFailed(session: CastSession, error: Int) = onSessionDisconnected()
    }

    private val progressListener = RemoteMediaClient.ProgressListener { progressMs, _ ->
        if (activeMedia != null && _castState.value.mediaId != null && !_castState.value.isEnded) {
            lastPositionMs = progressMs
            _castState.update { it.copy(positionMs = progressMs) }
        }
    }

    private val mediaClientCallback = object : RemoteMediaClient.Callback() {
        override fun onStatusUpdated() = onMediaStatusUpdated()
        override fun onMetadataUpdated() = onMediaStatusUpdated()
    }

    init {
        // CastContext must be created on the main thread.
        scope.launch { initialize() }
    }

    /** Creates the [CastContext] once; devices without Play Services stay unavailable instead of crashing. */
    fun initialize() {
        if (castContext != null) return
        try {
            val context = CastContext.getSharedInstance(context)
            castContext = context
            context.sessionManager.addSessionManagerListener(sessionListener, CastSession::class.java)
            _isCastAvailable.value = true
            context.sessionManager.currentCastSession?.let { onSessionConnected(it) }
        } catch (error: Exception) {
            Timber.tag(TAG).w(error, "Cast is not available on this device")
            _isCastAvailable.value = false
        }
    }

    /** Loads [mediaId] on the connected receiver. Returns false when there is no session or loading fails. */
    suspend fun cast(mediaId: UUID, startPositionMs: Long? = null): Boolean {
        val client = remoteMediaClient ?: return false
        val media = castMediaRepository.getCastMedia(mediaId) ?: return false

        stopReporting()
        val startMs = startPositionMs ?: media.resumePositionMs
        val request = MediaLoadRequestData.Builder()
            .setMediaInfo(buildMediaInfo(media))
            .setAutoplay(true)
            .setCurrentTime(startMs)
            .setActiveTrackIds(media.defaultSubtitleIndex?.let { longArrayOf(it.toLong()) } ?: LongArray(0))
            .build()
        val loaded = suspendCancellableCoroutine { continuation ->
            client.load(request).setResultCallback { result ->
                if (continuation.isActive) continuation.resume(result.status.isSuccess)
            }
        }
        if (!loaded) return false

        activeMedia = media
        lastPositionMs = startMs
        lastDurationMs = media.runtimeMs
        startReporting(media, startMs)
        onMediaStatusUpdated()
        return true
    }

    /** Changes the receiver volume by [delta] (0..1 scale). Returns false when there is no session. */
    fun adjustVolume(delta: Double): Boolean {
        val session = castContext?.sessionManager?.currentCastSession ?: return false
        return runCatching {
            session.volume = (session.volume + delta).coerceIn(0.0, 1.0)
            true
        }.getOrDefault(false)
    }

    /** Sets the receiver volume (0..1). */
    fun setVolume(volume: Float) {
        val session = castContext?.sessionManager?.currentCastSession ?: return
        val value = volume.coerceIn(0f, 1f)
        runCatching { session.volume = value.toDouble() }.onSuccess { _volume.value = value }
    }

    /** Starts scanning for Cast devices. Calls are reference counted; pair each with [stopDiscovery]. */
    fun startDiscovery() {
        if (castContext == null) return
        if (discoveryClients++ > 0) return
        val router = MediaRouter.getInstance(context).also { mediaRouter = it }
        router.addCallback(routeSelector, routerCallback, MediaRouter.CALLBACK_FLAG_PERFORM_ACTIVE_SCAN)
        refreshDevices()
    }

    fun stopDiscovery() {
        if (discoveryClients == 0) return
        if (--discoveryClients > 0) return
        mediaRouter?.removeCallback(routerCallback)
        _devices.value = emptyList()
    }

    /** Selects the device with [id] and lets the Cast SDK start a session on it. */
    fun selectDevice(id: String) {
        val route = mediaRouter?.routes?.firstOrNull { it.id == id } ?: return
        route.select()
        refreshDevices()
    }

    /** Ends the current session; [stopCasting] also stops the receiver application. */
    fun disconnect(stopCasting: Boolean) {
        castContext?.sessionManager?.endCurrentSession(stopCasting)
    }

    private fun refreshDevices() {
        val router = mediaRouter ?: return
        _devices.value = router.routes
            .filter { !it.isDefaultOrBluetooth && it.isEnabled && it.matchesSelector(routeSelector) }
            .map { route ->
                CastDevice(
                    id = route.id,
                    name = route.name,
                    description = route.description,
                    type = when (route.deviceType) {
                        MediaRouter.RouteInfo.DEVICE_TYPE_TV -> CastDeviceType.Tv
                        MediaRouter.RouteInfo.DEVICE_TYPE_SPEAKER -> CastDeviceType.Speaker
                        MediaRouter.RouteInfo.DEVICE_TYPE_GROUP -> CastDeviceType.Group
                        else -> CastDeviceType.Other
                    },
                    isSelected = route.isSelected,
                    isConnecting = route.connectionState == MediaRouter.RouteInfo.CONNECTION_STATE_CONNECTING,
                )
            }
    }

    private fun onSessionConnecting(session: CastSession) {
        val name = session.castDevice?.friendlyName ?: mediaRouter?.selectedRoute?.name.orEmpty()
        _connectionState.value = CastConnectionState.Connecting(name)
        refreshDevices()
    }

    fun consumeSessionEnd() {
        _sessionEnded.value = null
    }

    fun play() {
        remoteMediaClient?.play()
    }

    fun pause() {
        remoteMediaClient?.pause()
    }

    fun seekTo(positionMs: Long) {
        remoteMediaClient?.seek(MediaSeekOptions.Builder().setPosition(positionMs.coerceAtLeast(0L)).build())
    }

    fun seekBy(deltaMs: Long) {
        val client = remoteMediaClient ?: return
        val target = client.approximateStreamPosition + deltaMs
        val duration = lastDurationMs
        seekTo(if (duration > 0L) target.coerceIn(0L, duration) else target)
    }

    /** Selects the subtitle track with [trackId], or turns subtitles off when it is null. */
    fun selectSubtitle(trackId: Long?) {
        remoteMediaClient?.setActiveMediaTracks(trackId?.let { longArrayOf(it) } ?: LongArray(0))
    }

    /** Ends the cast session and returns the last known playback position in milliseconds. */
    fun stopCasting(): Long {
        val positionMs = remoteMediaClient?.approximateStreamPosition?.takeIf { activeMedia != null }
            ?: lastPositionMs
        lastPositionMs = positionMs
        castContext?.sessionManager?.endCurrentSession(true)
        return positionMs
    }

    private fun onSessionConnected(session: CastSession) {
        unregisterMediaClient()
        remoteMediaClient = session.remoteMediaClient?.also {
            it.registerCallback(mediaClientCallback)
            it.addProgressListener(progressListener, PROGRESS_LISTENER_INTERVAL_MS)
        }
        castSession?.removeCastListener(volumeListener)
        castSession = session.also { it.addCastListener(volumeListener) }
        _volume.value = session.volume.toFloat().coerceIn(0f, 1f)
        _deviceName.value = session.castDevice?.friendlyName
        _isConnected.value = true
        _connectionState.value = CastConnectionState.Connected(_deviceName.value.orEmpty())
        refreshDevices()
        onMediaStatusUpdated()
    }

    private fun onSessionDisconnected() {
        val media = activeMedia
        val positionMs = lastPositionMs
        stopReporting()
        unregisterMediaClient()
        remoteMediaClient = null
        castSession?.removeCastListener(volumeListener)
        castSession = null
        _isConnected.value = false
        _deviceName.value = null
        _connectionState.value = CastConnectionState.Disconnected
        refreshDevices()
        _castState.value = CastPlaybackState()
        media?.let { _sessionEnded.value = CastSessionEnd(it.mediaId, positionMs) }
    }

    private fun unregisterMediaClient() {
        remoteMediaClient?.unregisterCallback(mediaClientCallback)
        remoteMediaClient?.removeProgressListener(progressListener)
    }

    private fun onMediaStatusUpdated() {
        val client = remoteMediaClient ?: return
        val status = client.mediaStatus
        val info = status?.mediaInfo
        if (status == null || info == null) {
            _castState.value = CastPlaybackState()
            return
        }

        val playerState = status.playerState
        val isEnded = playerState == MediaStatus.PLAYER_STATE_IDLE &&
            status.idleReason == MediaStatus.IDLE_REASON_FINISHED
        val durationMs = client.streamDuration.takeIf { it > 0L } ?: activeMedia?.runtimeMs ?: 0L
        val positionMs = if (isEnded) durationMs else client.approximateStreamPosition
        lastPositionMs = positionMs
        lastDurationMs = durationMs

        val metadata = info.metadata
        val activeTrackIds = status.activeTrackIds
        val subtitleTracks = info.mediaTracks.orEmpty()
            .filter { it.type == MediaTrack.TYPE_TEXT }
            .map { CastSubtitleTrack(id = it.id, label = it.name ?: it.language ?: "", language = it.language) }

        _castState.value = CastPlaybackState(
            mediaId = info.customData?.optString(KEY_MEDIA_ID)?.let { runCatching { UUID.fromString(it) }.getOrNull() },
            title = metadata?.getString(MediaMetadata.KEY_TITLE),
            subtitle = metadata?.getString(MediaMetadata.KEY_SUBTITLE),
            imageUrl = metadata?.images?.firstOrNull()?.url?.toString(),
            isPlaying = playerState == MediaStatus.PLAYER_STATE_PLAYING,
            isBuffering = playerState == MediaStatus.PLAYER_STATE_BUFFERING ||
                playerState == MediaStatus.PLAYER_STATE_LOADING,
            positionMs = positionMs,
            durationMs = durationMs,
            subtitleTracks = subtitleTracks,
            activeSubtitleTrackId = subtitleTracks.firstOrNull { track -> activeTrackIds?.contains(track.id) == true }?.id,
            isEnded = isEnded,
        )

        val failed = playerState == MediaStatus.PLAYER_STATE_IDLE &&
            (status.idleReason == MediaStatus.IDLE_REASON_ERROR || status.idleReason == MediaStatus.IDLE_REASON_CANCELED)
        if (activeMedia != null && (isEnded || failed)) {
            stopReporting()
        }
    }

    private fun buildMediaInfo(media: CastMedia): MediaInfo {
        val metadata = MediaMetadata(
            if (media.subtitle != null) MediaMetadata.MEDIA_TYPE_TV_SHOW else MediaMetadata.MEDIA_TYPE_MOVIE
        ).apply {
            putString(MediaMetadata.KEY_TITLE, media.title)
            media.subtitle?.let { putString(MediaMetadata.KEY_SUBTITLE, it) }
            media.imageUrl?.let { addImage(WebImage(android.net.Uri.parse(it))) }
        }
        val tracks = media.subtitles.map { subtitle ->
            MediaTrack.Builder(subtitle.index.toLong(), MediaTrack.TYPE_TEXT)
                .setSubtype(MediaTrack.SUBTYPE_SUBTITLES)
                .setContentId(subtitle.url)
                .setContentType(SUBTITLE_MIME_TYPE)
                .setLanguage(subtitle.language)
                .setName(subtitle.label ?: subtitle.language ?: context.getString(R.string.browse_cast_subtitle_fallback, subtitle.index))
                .build()
        }
        return MediaInfo.Builder(media.url)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(media.mimeType)
            .setMetadata(metadata)
            .setMediaTracks(tracks)
            .setStreamDuration(media.runtimeMs)
            .setCustomData(JSONObject().put(KEY_MEDIA_ID, media.mediaId.toString()))
            .build()
    }

    private fun startReporting(media: CastMedia, positionMs: Long) {
        report(media, positionMs, isStart = true)
        progressJob = scope.launch {
            while (isActive) {
                delay(PROGRESS_INTERVAL_MS)
                val client = remoteMediaClient ?: continue
                lastPositionMs = client.approximateStreamPosition
                report(media, lastPositionMs, isPaused = client.isPaused)
                updateWatchProgress(media)
            }
        }
    }

    private fun stopReporting() {
        progressJob?.cancel()
        progressJob = null
        val media = activeMedia ?: return
        activeMedia = null
        report(media, lastPositionMs, isStop = true)
        updateWatchProgress(media)
    }

    private fun updateWatchProgress(media: CastMedia) {
        val positionMs = lastPositionMs
        val durationMs = lastDurationMs
        scope.launch(Dispatchers.IO) {
            try {
                mediaMetadataUpdater.updateWatchProgress(media.mediaId, positionMs, durationMs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Local cache update failed")
            }
        }
    }

    private fun report(
        media: CastMedia,
        positionMs: Long,
        isPaused: Boolean = false,
        isStart: Boolean = false,
        isStop: Boolean = false,
    ) {
        val ticks = positionMs * 10_000
        val runtimeTicks = lastDurationMs * 10_000
        scope.launch(Dispatchers.IO) {
            try {
                when {
                    isStart -> playbackProgressReporter.reportPlaybackStart(media.mediaId, ticks, media.reportContext)
                    isStop -> {
                        playbackProgressReporter.reportPlaybackStopped(media.mediaId, ticks, media.reportContext)
                        mediaDownloadController.syncSmartDownloadsForEpisode(media.mediaId)
                    }
                    else -> playbackProgressReporter.reportPlaybackProgress(
                        media.mediaId,
                        ticks,
                        isPaused,
                        media.reportContext,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Timber.tag(TAG).e(e, "Report failed")
                savePendingProgress(media, ticks, runtimeTicks)
            }
        }
    }

    private suspend fun savePendingProgress(media: CastMedia, positionTicks: Long, runtimeTicks: Long) {
        if (runtimeTicks <= 0L) return
        try {
            pendingPlaybackProgressRepository.upsert(media.mediaId, positionTicks, runtimeTicks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Saving pending progress failed")
        }
    }

    private companion object {
        const val TAG = "CastManager"
        const val KEY_MEDIA_ID = "mediaId"
        const val SUBTITLE_MIME_TYPE = "text/vtt"
        const val PROGRESS_INTERVAL_MS = 5_000L
        const val PROGRESS_LISTENER_INTERVAL_MS = 1_000L
    }
}
