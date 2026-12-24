package hu.bbara.purefin.core.player.manager

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.android.scopes.ViewModelScoped
import hu.bbara.purefin.core.data.PlayableMediaRepository
import hu.bbara.purefin.core.data.PlaybackMediaItemTag
import hu.bbara.purefin.core.data.PlaybackMethod
import hu.bbara.purefin.core.data.PlaybackReportContext
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.core.player.isSameLanguage
import hu.bbara.purefin.core.player.model.MetadataState
import hu.bbara.purefin.core.player.model.PlaybackProgressSnapshot
import hu.bbara.purefin.core.player.model.PlaybackStats
import hu.bbara.purefin.core.player.model.PlaybackStateSnapshot
import hu.bbara.purefin.core.player.model.SegmentStatus
import hu.bbara.purefin.core.player.model.TrackOption
import hu.bbara.purefin.core.player.model.TrackType
import hu.bbara.purefin.core.player.preference.TrackMatcher
import hu.bbara.purefin.core.player.preference.TrackPreferencesRepository
import hu.bbara.purefin.core.settings.SegmentSkipMode
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.settings.SettingsRepository
import hu.bbara.purefin.model.AudioTrackProperties
import hu.bbara.purefin.model.MediaSegment
import hu.bbara.purefin.model.PlayableMedia
import hu.bbara.purefin.model.SegmentType
import hu.bbara.purefin.model.SubtitleTrackProperties
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject
import kotlin.math.abs

/**
 * Encapsulates the Media3 [Player] wiring and exposes reactive updates for the UI layer.
 */
@ViewModelScoped
@OptIn(UnstableApi::class)
class PlayerManager @Inject constructor(
    val player: Player,
    private val trackMapper: TrackMapper,
    private val playableMediaRepository: PlayableMediaRepository,
    private val trackPreferencesRepository: TrackPreferencesRepository,
    private val trackMatcher: TrackMatcher,
    private val settingsRepository: SettingsRepository,
    @param:ApplicationContext private val context: Context
) {
    companion object {
        private const val SEEK_SETTLE_TOLERANCE_MS = 750L
        private const val PROGRESS_POLL_INTERVAL_MS = 500L

        // Only decoder and unsupported-format failures can be fixed by switching to a transcoded stream.
        private val TRANSCODING_FALLBACK_ERROR_CODES = setOf(
            PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
            PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
            PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
            PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FAILED,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
            PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        )
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val exoPlayer = player as ExoPlayer
    private val mediaSegmentManager = MediaSegmentManager(exoPlayer)

    private val _currentMediaId = MutableStateFlow<UUID?>(null)
    val currentMediaId: StateFlow<UUID?> = _currentMediaId.asStateFlow()
    private val _playlist = MutableStateFlow(emptyList<PlayableMedia>())
    val playlist: StateFlow<List<PlayableMedia>> = _playlist.asStateFlow()

    val currentPlayableMedia: Flow<PlayableMedia?> =
        combine(_currentMediaId, _playlist) { mediaId, playlist ->
            playlist.firstOrNull { it.id == mediaId }
        }

    private val isProgressPollingActive = MutableStateFlow(false)
    private var pendingSeekPositionMs: Long? = null
    private var pendingFallbackSeek: PendingFallbackSeek? = null
    private var startFromBeginningMediaId: UUID? = null
    private var startPosition: Pair<UUID, Long>? = null
    private val _playbackState = MutableStateFlow(PlaybackStateSnapshot())

    val playbackState: StateFlow<PlaybackStateSnapshot> = _playbackState.asStateFlow()
    private val _progress = MutableStateFlow(PlaybackProgressSnapshot())

    val progress: StateFlow<PlaybackProgressSnapshot> = _progress.asStateFlow()
    private val _metadata = MutableStateFlow(MetadataState())

    val metadata: StateFlow<MetadataState> = _metadata.asStateFlow()
    private val _tracks = MutableStateFlow(TrackSelectionState())
    val tracks: StateFlow<TrackSelectionState> = _tracks.asStateFlow()
    private val _playbackStats = MutableStateFlow<PlaybackStats?>(null)
    val playbackStats: StateFlow<PlaybackStats?> = _playbackStats.asStateFlow()
    private val _activeSkippableSegment = MutableStateFlow<MediaSegment?>(null)

    val activeSkippableSegment: StateFlow<MediaSegment?> = _activeSkippableSegment.asStateFlow()

    private var skipIntroMode = SettingsOptions.skipIntroMode.defaultValue
    private var skipOutroMode = SettingsOptions.skipOutroMode.defaultValue
    private var skipRecapMode = SettingsOptions.skipRecapMode.defaultValue
    private val autoSkippedSegmentIds = mutableSetOf<UUID>()

    private val mediaSegmentListener = object : MediaSegmentManager.MediaSegmentListener {
        override fun onEvent(mediaSegment: MediaSegment, status: SegmentStatus) {
            handleMediaSegmentEvent(mediaSegment, status)
        }
    }

    private val listener = object : Player.Listener {
        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            syncPendingSeek(newPosition.positionMs)
            // The polling loop is idle while paused, so publish the new position once.
            updateProgress()
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode in TRANSCODING_FALLBACK_ERROR_CODES && switchToTranscodingFallback()) {
                return
            }
            _playbackState.update {
                it.copy(error = mapPlayerError(error))
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            clearActiveSkippableSegment()
            val mediaId = mediaItem?.mediaId?.let { UUID.fromString(it) }
            if (mediaId != _currentMediaId.value) autoSkippedSegmentIds.clear()
            _currentMediaId.value = mediaId
            scope.launch {
                val currentMedia = _playlist.value.firstOrNull { it.id == _currentMediaId.value }
                if (currentMedia == null) {
                    _playbackState.update { it.copy(error = context.getString(R.string.player_error_not_in_playlist)) }
                    return@launch
                }
                val fallbackSeek = pendingFallbackSeek
                pendingFallbackSeek = null
                val fallbackSeekPositionMs = fallbackSeek
                    ?.takeIf { it.mediaId == mediaItem?.mediaId }
                    ?.positionMs
                val startFromBeginning = startFromBeginningMediaId == currentMedia.id
                if (startFromBeginning) startFromBeginningMediaId = null
                val explicitStartPositionMs = startPosition
                    ?.takeIf { it.first == currentMedia.id }
                    ?.second
                if (explicitStartPositionMs != null) startPosition = null
                seekTo(
                    fallbackSeekPositionMs
                        ?: explicitStartPositionMs
                        ?: if (startFromBeginning) 0L else currentMedia.resumePositionMs
                )
                installMediaSegments(currentMedia.mediaSegments)
                // Only updatePlaylist when episodes are being played. First item is handled when playMedia is being called first time.
                if (fallbackSeekPositionMs == null && currentMedia is PlayableMedia.Episode) {
                    updatePlaylist()
                }
            }
        }

        override fun onEvents(player: Player, events: Player.Events) {
            isProgressPollingActive.value = player.isPlaying || player.playbackState == Player.STATE_BUFFERING
            updateFromPlayer(player)
            if (events.contains(Player.EVENT_TRACKS_CHANGED)) {
                scope.launch {
                    applyTrackPreferences()
                }
            }
        }
    }

    init {
        mediaSegmentManager.registerListener(mediaSegmentListener)
        player.addListener(listener)
        updateFromPlayer(player)
        observeAutoPlayNextMedia()
        observeSegmentSkipModes()
        startProgressLoop()
    }

    private fun observeAutoPlayNextMedia() {
        scope.launch {
            settingsRepository.value(SettingsOptions.autoPlayNextMedia).collect { autoPlayNextMedia ->
                exoPlayer.pauseAtEndOfMediaItems = !autoPlayNextMedia
            }
        }
    }

    private fun observeSegmentSkipModes() {
        scope.launch {
            settingsRepository.value(SettingsOptions.skipIntroMode).collect { skipIntroMode = it }
        }
        scope.launch {
            settingsRepository.value(SettingsOptions.skipOutroMode).collect { skipOutroMode = it }
        }
        scope.launch {
            settingsRepository.value(SettingsOptions.skipRecapMode).collect { skipRecapMode = it }
        }
    }

    fun play(mediaId: UUID, startFromBeginning: Boolean = false, startPositionMs: Long? = null) {
        scope.launch {
            startFromBeginningMediaId = mediaId.takeIf { startFromBeginning }
            startPosition = startPositionMs?.let { mediaId to it }
            // A previous session (local pause or cast handoff) may have left the player paused.
            player.playWhenReady = true
            if (_playlist.value.map { it.id }.contains(mediaId)) {
                playFromPlaylist(mediaId)
            } else {
                playNewMedia(mediaId)
            }
        }
    }

    private fun playFromPlaylist(mediaId: UUID) {
        val index = _playlist.value.indexOfFirst { it.id == mediaId }
        if (index != -1) {
            val explicitStartPositionMs = startPosition?.takeIf { it.first == mediaId }?.second
            if (index == player.currentMediaItemIndex &&
                (startFromBeginningMediaId == mediaId || explicitStartPositionMs != null)
            ) {
                // No media item transition happens for the current item, so seek directly.
                startFromBeginningMediaId = null
                startPosition = null
                player.seekTo(explicitStartPositionMs ?: 0L)
            } else {
                player.seekToDefaultPosition(index)
            }
        } else {
            _playbackState.update { it.copy(error = context.getString(R.string.player_error_not_in_playlist)) }
        }
    }

    private suspend fun playNewMedia(mediaId: UUID) {
        val playableMedia = playableMediaRepository.getPlayableMedia(mediaId)
        if (playableMedia == null) {
            _playbackState.update { it.copy(error = context.getString(R.string.player_error_not_found)) }
            return
        }
        // setMediaItem replaces the whole timeline, so the playlist must start over as well.
        _playlist.value = listOf(playableMedia)
        player.setMediaItem(playableMedia.mediaItem)
        player.prepare()
    }

    private suspend fun updatePlaylist() {
        val currentId = _currentMediaId.value ?: return
        val nextUpPlayableMedias = playableMediaRepository.getNextUpPlayableMedias(
            episodeId = currentId,
            existingIds = _playlist.value.map { it.id }.toSet(),
            count = 10
        )
        // The queue may have been replaced by playNewMedia while the request was in flight.
        if (_playlist.value.none { it.id == currentId }) return
        addToQueue(nextUpPlayableMedias)
    }

    private fun addToQueue(playableMedias: List<PlayableMedia>) {
        _playlist.update { it + playableMedias }
        player.addMediaItems(playableMedias.map { it.mediaItem })
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun pausePlayback() {
        if (player.isPlaying) {
            player.pause()
        }
    }

    fun resumePlayback() {
        if (!player.isPlaying) {
            player.play()
        }
    }

    fun seekTo(positionMs: Long) {
        val target = clampSeekPosition(positionMs)
        clearActiveSegmentIfPositionOutside(target)
        pendingSeekPositionMs = target
        _progress.update { progress ->
            progress.copy(
                durationMs = resolveDurationMs(),
                positionMs = target,
                isLive = player.isCurrentMediaItemLive
            )
        }
        player.seekTo(target)
    }

    fun seekBy(deltaMs: Long) {
        val basePosition = pendingSeekPositionMs ?: player.currentPosition
        val target = clampSeekPosition(basePosition + deltaMs)
        seekTo(target)
    }

    fun setPlaybackSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
    }

    fun seekToLiveEdge() {
        clearPendingSeek()
        if (player.isCurrentMediaItemLive) {
            player.seekToDefaultPosition()
            player.play()
        }
    }

    fun next() {
        clearPendingSeek()
        clearActiveSkippableSegment()
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
        }
    }

    fun previous() {
        clearPendingSeek()
        clearActiveSkippableSegment()
        if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        }
    }

    fun selectTrack(option: TrackOption) {
        scope.launch {
            if (option.type != TrackType.VIDEO) {
                saveTrackPreference(option)
            }
            applyTrackSelection(option)
        }
    }

    private fun applyTrackSelection(option: TrackOption) {
        val builder = player.trackSelectionParameters.buildUpon()
        when (option.type) {
            TrackType.TEXT -> {
                if (option.isOff) {
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                } else {
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
                    builder.addOverride(
                        TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex))
                    )
                }
            }

            TrackType.AUDIO -> {
                builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)
                val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
                builder.addOverride(
                    TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex))
                )
            }

            TrackType.VIDEO -> {
                builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
                builder.addOverride(
                    TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex))
                )
            }
        }
        player.trackSelectionParameters = builder.build()
    }

    private fun installMediaSegments(mediaSegments: List<MediaSegment>) {
        mediaSegmentManager.addMediaSegments(
            mediaSegments = mediaSegments
        )
    }

    fun retry() {
        val currentMediaItem = player.currentMediaItem
        val mediaId = currentMediaItem?.mediaId?.let { UUID.fromString(it) }
        val positionMs = fallbackPositionMs()
        clearPendingSeek()
        clearActiveSkippableSegment()
        if (mediaId == null || currentMediaItem.playbackReportContext()?.playMethod != PlaybackMethod.TRANSCODE) {
            player.prepare()
            player.playWhenReady = true
            return
        }
        // The server never restarts a failed conversion, so a new stream has to be requested.
        _playbackState.update { it.copy(error = null, isBuffering = true) }
        scope.launch {
            val playableMedia = playableMediaRepository.getPlayableMedia(mediaId)
            if (player.currentMediaItem?.mediaId != currentMediaItem.mediaId) return@launch
            if (playableMedia == null) {
                player.prepare()
            } else {
                replaceCurrentMediaItem(playableMedia.mediaItem, positionMs)
            }
            player.playWhenReady = true
        }
    }

    fun skipActiveSegment() {
        val mediaSegment = _activeSkippableSegment.value ?: return
        seekTo(mediaSegment.endMs)
        clearActiveSkippableSegment()
    }

    fun clearError() {
        _playbackState.update { it.copy(error = null) }
    }

    private suspend fun applyTrackPreferences() {
        val currentMedia = currentPlayableMedia.firstOrNull() ?: return
        val currentTrackState = _tracks.value
        if (currentTrackState.audioTracks.isEmpty() && currentTrackState.textTracks.isEmpty()) return

        val preferences = trackPreferencesRepository
            .getMediaPreferences(currentMedia.preferenceMediaId.toString())
            .firstOrNull()

        // Apply audio preference
        val audioPreference = preferences?.audioPreference
        if (audioPreference != null) {
            val matchedAudio = trackMatcher.findBestAudioMatch(
                currentTrackState.audioTracks,
                audioPreference
            )
            if (matchedAudio != null && matchedAudio.id != currentTrackState.selectedAudioTrackId) {
                applyTrackSelection(matchedAudio)
            }
        } else {
            applyPreferredAudioLanguage(currentTrackState)
        }

        // Apply subtitle preference
        val subtitlePreference = preferences?.subtitlePreference
        if (subtitlePreference != null) {
            val matchedSubtitle = trackMatcher.findBestSubtitleMatch(
                currentTrackState.textTracks,
                subtitlePreference
            )
            if (matchedSubtitle != null && matchedSubtitle.id != currentTrackState.selectedTextTrackId) {
                applyTrackSelection(matchedSubtitle)
            }
        } else {
            applyPreferredSubtitleLanguage(currentTrackState)
        }
    }

    private suspend fun applyPreferredAudioLanguage(trackState: TrackSelectionState) {
        val language = settingsRepository.value(SettingsOptions.preferredAudioLanguage).first()
        if (language == SettingsOptions.NO_PREFERRED_LANGUAGE) return

        val selected = trackState.audioTracks.firstOrNull { it.id == trackState.selectedAudioTrackId }
        if (selected != null && isSameLanguage(selected.language, language)) return
        trackState.audioTracks
            .firstOrNull { isSameLanguage(it.language, language) }
            ?.let(::applyTrackSelection)
    }

    private suspend fun applyPreferredSubtitleLanguage(trackState: TrackSelectionState) {
        val language = settingsRepository.value(SettingsOptions.preferredSubtitleLanguage).first()
        if (language == SettingsOptions.NO_PREFERRED_LANGUAGE) return

        val selected = trackState.textTracks.firstOrNull { it.id == trackState.selectedTextTrackId }
        val preferred = if (language == SettingsOptions.SUBTITLES_OFF) {
            trackState.textTracks.firstOrNull { it.isOff }
        } else {
            if (selected != null && !selected.forced && isSameLanguage(selected.language, language)) return
            // Full subtitles win over forced ones.
            trackState.textTracks
                .filter { isSameLanguage(it.language, language) }
                .minByOrNull { it.forced }
        }
        if (preferred != null && preferred.id != selected?.id) {
            applyTrackSelection(preferred)
        }
    }

    private suspend fun saveTrackPreference(option: TrackOption) {
        val preferenceMediaId = currentPlayableMedia.firstOrNull()
            ?.preferenceMediaId
            ?.toString()
            ?: return

        when (option.type) {
            TrackType.AUDIO -> {
                val properties = AudioTrackProperties(
                    language = option.language,
                    channelCount = option.channelCount,
                    label = option.label
                )
                trackPreferencesRepository.saveAudioPreference(preferenceMediaId, properties)
            }

            TrackType.TEXT -> {
                val properties = SubtitleTrackProperties(
                    language = option.language,
                    forced = option.forced,
                    label = option.label,
                    isOff = option.isOff
                )
                trackPreferencesRepository.saveSubtitlePreference(preferenceMediaId, properties)
            }

            TrackType.VIDEO -> {
                // Video preferences not implemented in this feature
            }
        }
    }

    fun release() {
        clearActiveSkippableSegment()
        mediaSegmentManager.release()
        scope.cancel()
        player.removeListener(listener)
        player.release()
    }

    private fun startProgressLoop() {
        scope.launch {
            isProgressPollingActive.collectLatest { active ->
                updateProgress()
                while (active) {
                    delay(PROGRESS_POLL_INTERVAL_MS)
                    updateProgress()
                }
            }
        }
    }

    private fun updateProgress() {
        val duration = player.duration.takeIf { it > 0 } ?: _progress.value.durationMs
        val actualPosition = player.currentPosition
        syncPendingSeek(actualPosition)
        val position = pendingSeekPositionMs ?: actualPosition
        val buffered = player.bufferedPosition
        _progress.value = PlaybackProgressSnapshot(
            durationMs = duration,
            positionMs = position,
            bufferedMs = buffered,
            isLive = player.isCurrentMediaItemLive
        )
    }

    private fun updateFromPlayer(player: Player) {
        val currentMediaItem = player.currentMediaItem
        val playbackState = player.playbackState
        val playbackReportContext = currentMediaItem?.playbackReportContext()
        val currentMetadata = player.mediaMetadata
        val playerError = player.playerError

        _playbackState.value = PlaybackStateSnapshot(
            isPlaying = player.isPlaying,
            isBuffering = playbackState == Player.STATE_BUFFERING,
            isEnded = playbackState == Player.STATE_ENDED,
            playbackSpeed = player.playbackParameters.speed,
            error = mapPlayerError(playerError)
        )
        _metadata.value = MetadataState(
            mediaId = currentMediaItem?.mediaId,
            title = currentMetadata.title?.toString(),
            subtitle = currentMetadata.subtitle?.toString(),
            playbackReportContext = playbackReportContext,
        )
        _tracks.value = trackMapper.map(player.currentTracks)
        refreshPlaybackStats()
    }

    /** Adaptive format switches do not raise player events, so the UI polls this while the stats are visible. */
    fun refreshPlaybackStats() {
        val currentMediaItem = player.currentMediaItem ?: run {
            _playbackStats.value = null
            return
        }
        val playMethod = currentMediaItem.playbackReportContext()?.playMethod
        val transcodeReasons = if (playMethod == PlaybackMethod.TRANSCODE) {
            currentMediaItem.localConfiguration?.uri
                ?.getQueryParameter("TranscodeReasons")
                ?.split(',')
                ?.filter { it.isNotBlank() }
                ?.map { it.replace(Regex("(?<=[a-z0-9])(?=[A-Z])"), " ") }
                .orEmpty()
        } else {
            emptyList()
        }
        val video = exoPlayer.videoFormat
        val audio = exoPlayer.audioFormat
        _playbackStats.value = PlaybackStats(
            playMethod = playMethod,
            transcodeReasons = transcodeReasons,
            videoCodec = video?.codecLabel(),
            videoWidth = video?.width?.takeIf { it != Format.NO_VALUE },
            videoHeight = video?.height?.takeIf { it != Format.NO_VALUE },
            videoFrameRate = video?.frameRate?.takeIf { it != Format.NO_VALUE.toFloat() },
            videoBitrate = video?.bitrate?.takeIf { it != Format.NO_VALUE },
            audioCodec = audio?.codecLabel(),
            audioChannels = audio?.channelCount?.takeIf { it != Format.NO_VALUE },
            audioBitrate = audio?.bitrate?.takeIf { it != Format.NO_VALUE },
        )
    }

    private fun Format.codecLabel(): String? {
        return (sampleMimeType?.substringAfter('/') ?: codecs)?.uppercase()
    }

    private fun clampSeekPosition(positionMs: Long): Long {
        val duration = resolveDurationMs()
        return if (duration > 0) {
            positionMs.coerceIn(0L, duration)
        } else {
            positionMs.coerceAtLeast(0L)
        }
    }

    private fun resolveDurationMs(): Long {
        return player.duration.takeIf { it > 0 } ?: _progress.value.durationMs
    }

    private fun clearPendingSeek() {
        pendingSeekPositionMs = null
    }

    private fun clearActiveSkippableSegment() {
        _activeSkippableSegment.value = null
    }

    private fun clearActiveSegmentIfPositionOutside(positionMs: Long) {
        val activeSegment = _activeSkippableSegment.value ?: return
        if (positionMs < activeSegment.startMs || positionMs >= activeSegment.endMs) {
            clearActiveSkippableSegment()
        }
    }

    private fun handleMediaSegmentEvent(mediaSegment: MediaSegment, status: SegmentStatus) {
        if (mediaSegment.type == SegmentType.MAIN_CONTENT) return
        when (status) {
            SegmentStatus.START -> {
                val mode = when (mediaSegment.type) {
                    SegmentType.INTRO -> skipIntroMode
                    SegmentType.OUTRO, SegmentType.PREVIEW -> skipOutroMode
                    SegmentType.RECAP -> skipRecapMode
                    else -> SegmentSkipMode.BUTTON
                }
                when (mode) {
                    SegmentSkipMode.OFF -> Unit
                    SegmentSkipMode.BUTTON -> _activeSkippableSegment.value = mediaSegment
                    SegmentSkipMode.AUTO_SKIP -> {
                        // Skip once per segment; if the user seeks back into it, offer the button instead.
                        if (autoSkippedSegmentIds.add(mediaSegment.id)) {
                            seekTo(mediaSegment.endMs)
                        } else {
                            _activeSkippableSegment.value = mediaSegment
                        }
                    }
                }
            }
            SegmentStatus.END -> {
                if (_activeSkippableSegment.value?.id == mediaSegment.id) {
                    clearActiveSkippableSegment()
                }
            }
        }
    }

    private fun mapPlayerError(error: PlaybackException?): String? {
        val tag = player.currentMediaItem?.localConfiguration?.tag as? PlaybackMediaItemTag
        if (error != null && tag?.playbackReportContext?.playMethod == PlaybackMethod.TRANSCODE) {
            return context.getString(R.string.player_error_transcoding)
        }
        return error?.errorCodeName ?: error?.localizedMessage ?: error?.message
    }

    private fun switchToTranscodingFallback(): Boolean {
        val currentMediaItem = player.currentMediaItem ?: return false
        val playbackTag = currentMediaItem.localConfiguration?.tag as? PlaybackMediaItemTag
            ?: return false
        val fallbackUrl = playbackTag.transcodingFallbackUrl?.takeIf { it.isNotBlank() } ?: return false
        if (player.currentMediaItemIndex == C.INDEX_UNSET) return false

        val fallbackMediaItem = currentMediaItem.buildUpon()
            .setUri(fallbackUrl)
            .setTag(
                playbackTag.copy(
                    playbackReportContext = playbackTag.playbackReportContext.copy(
                        playMethod = PlaybackMethod.TRANSCODE
                    ),
                    transcodingFallbackUrl = null,
                )
            )
            .build()
        val playWhenReady = player.playWhenReady

        replaceCurrentMediaItem(fallbackMediaItem, fallbackPositionMs())
        player.playWhenReady = playWhenReady
        _playbackState.update { it.copy(error = null) }

        return true
    }

    /** Swaps the stream of the current item and continues it at [positionMs]. */
    private fun replaceCurrentMediaItem(mediaItem: MediaItem, positionMs: Long) {
        val currentMediaItemIndex = player.currentMediaItemIndex
        pendingFallbackSeek = PendingFallbackSeek(
            mediaId = mediaItem.mediaId,
            positionMs = positionMs,
        )
        clearStalePendingFallbackSeek(mediaItem.mediaId)
        player.replaceMediaItem(currentMediaItemIndex, mediaItem)
        replacePlaylistMediaItem(mediaItem)
        clearActiveSkippableSegment()
        player.seekTo(currentMediaItemIndex, positionMs)
        player.prepare()
    }

    private fun fallbackPositionMs(): Long {
        val positionMs = pendingSeekPositionMs ?: player.currentPosition
        return if (positionMs > 0L) {
            positionMs
        } else {
            _progress.value.positionMs.coerceAtLeast(0L)
        }
    }

    private fun replacePlaylistMediaItem(mediaItem: MediaItem) {
        val mediaId = runCatching { UUID.fromString(mediaItem.mediaId) }.getOrNull() ?: return
        _playlist.update { playlist ->
            playlist.map { playableMedia ->
                if (playableMedia.id == mediaId) {
                    playableMedia.withMediaItem(mediaItem)
                } else {
                    playableMedia
                }
            }
        }
    }

    private fun PlayableMedia.withMediaItem(mediaItem: MediaItem): PlayableMedia {
        return when (this) {
            is PlayableMedia.Episode -> copy(mediaItem = mediaItem)
            is PlayableMedia.Movie -> copy(mediaItem = mediaItem)
            is PlayableMedia.Series -> copy(mediaItem = mediaItem)
        }
    }

    private fun MediaItem.playbackReportContext(): PlaybackReportContext? {
        return when (val tag = localConfiguration?.tag) {
            is PlaybackMediaItemTag -> tag.playbackReportContext
            is PlaybackReportContext -> tag
            else -> null
        }
    }

    private fun clearStalePendingFallbackSeek(mediaId: String) {
        scope.launch {
            delay(1_000)
            if (pendingFallbackSeek?.mediaId == mediaId) {
                pendingFallbackSeek = null
            }
        }
    }

    private data class PendingFallbackSeek(
        val mediaId: String,
        val positionMs: Long,
    )

    private fun syncPendingSeek(positionMs: Long) {
        val pendingPosition = pendingSeekPositionMs ?: return
        if (abs(positionMs - pendingPosition) <= SEEK_SETTLE_TOLERANCE_MS) {
            clearPendingSeek()
        }
    }
}
