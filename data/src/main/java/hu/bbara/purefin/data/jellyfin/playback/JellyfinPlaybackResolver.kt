package hu.bbara.purefin.data.jellyfin.playback

import hu.bbara.purefin.core.data.PlaybackMethod
import hu.bbara.purefin.core.data.PlaybackReportContext
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.core.player.isSameLanguage
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.MediaStreamType
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JellyfinPlaybackResolver @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val userSessionRepository: UserSessionRepository,
    private val playbackProfilePolicy: PlaybackProfilePolicy,
) {

    /**
     * [maxBitrate] limits the streaming quality. [audioLanguage] selects the audio stream of a
     * transcoded stream, which unlike a direct stream only carries a single one.
     */
    suspend fun getPlaybackSource(
        mediaId: UUID,
        maxBitrate: Int? = null,
        audioLanguage: String? = null,
    ): PlaybackSource? = withContext(Dispatchers.IO) {
        val serverUrl = userSessionRepository.serverUrl.first().trim()
        if (serverUrl.isBlank()) {
            return@withContext null
        }

        val deviceProfile = playbackProfilePolicy.create()
        val playbackInfo = jellyfinApiClient.getPlaybackInfo(
            mediaId = mediaId,
            deviceProfile = maxBitrate?.let { deviceProfile.copy(maxStreamingBitrate = it) } ?: deviceProfile,
        ) ?: return@withContext null

        if (playbackInfo.errorCode != null) {
            Timber.tag(TAG).w("Playback info failed for $mediaId with ${playbackInfo.errorCode}")
            return@withContext null
        }

        if (playbackInfo.mediaSources.isEmpty()) {
            Timber.tag(TAG).w("No media sources available for $mediaId")
            return@withContext null
        }

        val mediaSource = playbackInfo.mediaSources.first()
        val directPlayUrl = jellyfinApiClient.getVideoStreamUrl(
            itemId = mediaId,
            mediaSourceId = mediaSource.id,
        )
        if (directPlayUrl.isBlank()) {
            Timber.tag(TAG).e("Direct play URL is blank for $mediaId")
            return@withContext null
        }

        val transcodingUrl = mediaSource.transcodingUrl
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { url -> resolveUrl(serverUrl, url) }
        val requiresTranscoding = maxBitrate != null &&
            transcodingUrl != null &&
            (mediaSource.bitrate ?: 0) > maxBitrate
        val audioStreamIndex = audioLanguage
            ?.takeIf { requiresTranscoding }
            ?.let { language ->
                mediaSource.mediaStreams.orEmpty().firstOrNull {
                    it.type == MediaStreamType.AUDIO && isSameLanguage(it.language, language)
                }?.index
            }

        PlaybackSource(
            mediaSource = mediaSource,
            directPlayUrl = directPlayUrl,
            transcodingUrl = if (audioStreamIndex != null) {
                transcodingUrl?.replace(AUDIO_STREAM_INDEX, audioStreamIndex.toString())
            } else {
                transcodingUrl
            },
            requiresTranscoding = requiresTranscoding,
            playbackReportContext = PlaybackReportContext(
                playMethod = if (requiresTranscoding) PlaybackMethod.TRANSCODE else PlaybackMethod.DIRECT_PLAY,
                mediaSourceId = mediaSource.id,
                audioStreamIndex = audioStreamIndex ?: mediaSource.defaultAudioStreamIndex,
                subtitleStreamIndex = mediaSource.defaultSubtitleStreamIndex,
                playSessionId = playbackInfo.playSessionId,
            ),
        )
    }

    private fun resolveUrl(serverUrl: String, url: String): String {
        if (
            url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
        ) {
            return url
        }
        return "${serverUrl.trimEnd('/')}/${url.trimStart('/')}"
    }

    private companion object {
        private const val TAG = "PlaybackResolver"
        private val AUDIO_STREAM_INDEX = Regex("(?<=[?&]AudioStreamIndex=)\\d+")
    }
}
