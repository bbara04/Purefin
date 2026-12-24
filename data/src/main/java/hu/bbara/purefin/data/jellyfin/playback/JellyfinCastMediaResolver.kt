package hu.bbara.purefin.data.jellyfin.playback

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.model.episodeLabel
import hu.bbara.purefin.core.data.CastMedia
import hu.bbara.purefin.core.data.CastMediaRepository
import hu.bbara.purefin.core.data.CastSubtitle
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.PlaybackMethod
import hu.bbara.purefin.core.data.PlaybackReportContext
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.core.player.isSameLanguage
import hu.bbara.purefin.core.player.preference.TrackPreferencesRepository
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.settings.SettingsRepository
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.jellyfin.sdk.model.api.BaseItemDto
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.MediaSourceInfo
import org.jellyfin.sdk.model.api.MediaStreamType
import org.jellyfin.sdk.model.api.SubtitleDeliveryMethod
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JellyfinCastMediaResolver @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val userSessionRepository: UserSessionRepository,
    private val trackPreferencesRepository: TrackPreferencesRepository,
    private val networkMonitor: NetworkMonitor,
    private val settingsRepository: SettingsRepository,
    private val streamingQualityProvider: StreamingQualityProvider,
    @ApplicationContext private val context: Context,
) : CastMediaRepository {

    override suspend fun getCastMedia(mediaId: UUID): CastMedia? = withContext(Dispatchers.IO) {
        if (!networkMonitor.isOnline.first()) return@withContext null
        try {
            resolve(mediaId)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            networkMonitor.checkConnection()
            Timber.tag(TAG).w(error, "Unable to resolve cast media $mediaId")
            null
        }
    }

    private suspend fun resolve(mediaId: UUID): CastMedia? {
        val serverUrl = userSessionRepository.serverUrl.first().trim().trimEnd('/')
        val accessToken = userSessionRepository.accessToken.first()
        if (serverUrl.isBlank() || accessToken.isBlank()) return null

        val baseItem = jellyfinApiClient.getItemInfo(mediaId) ?: return null
        val deviceProfile = JellyfinChromecastDeviceProfile.create()
        val maxBitrate = listOfNotNull(deviceProfile.maxStreamingBitrate, streamingQualityProvider.maxBitrate())
            .minOrNull()
        val playbackInfo = jellyfinApiClient.getPlaybackInfo(
            mediaId = mediaId,
            deviceProfile = deviceProfile.copy(maxStreamingBitrate = maxBitrate),
        ) ?: return null
        if (playbackInfo.errorCode != null) {
            Timber.tag(TAG).w("Cast playback info failed for $mediaId with ${playbackInfo.errorCode}")
            return null
        }
        val mediaSource = playbackInfo.mediaSources.firstOrNull() ?: return null
        val mediaSourceId = mediaSource.id ?: mediaId.toString().replace("-", "")

        val transcodingUrl = mediaSource.transcodingUrl?.trim()?.takeIf { it.isNotBlank() }
        val isDirectPlay = transcodingUrl == null && mediaSource.supportsDirectPlay
        val url = when {
            isDirectPlay -> "$serverUrl/Videos/$mediaId/stream?static=true" +
                "&MediaSourceId=$mediaSourceId&api_key=$accessToken"
            transcodingUrl != null -> withApiKey(resolveUrl(serverUrl, transcodingUrl), accessToken)
            else -> return null
        }
        val mimeType = when {
            !isDirectPlay -> MIME_HLS
            mediaSource.container.orEmpty().contains("webm", ignoreCase = true) -> MIME_WEBM
            else -> MIME_MP4
        }

        val subtitles = externalSubtitles(mediaId, mediaSourceId, mediaSource, serverUrl, accessToken)
        val defaultSubtitleIndex = pickDefaultSubtitle(baseItem, mediaId, mediaSource, subtitles)
        val runtimeTicks = mediaSource.runTimeTicks ?: baseItem.runTimeTicks ?: 0L

        return CastMedia(
            mediaId = mediaId,
            url = url,
            mimeType = mimeType,
            title = baseItem.seriesName ?: baseItem.name ?: context.getString(R.string.media_unknown_name),
            subtitle = subtitleLabel(baseItem),
            imageUrl = "$serverUrl/Items/$mediaId/Images/Primary?api_key=$accessToken",
            runtimeMs = runtimeTicks / TICKS_PER_MS,
            resumePositionMs = (baseItem.userData?.playbackPositionTicks ?: 0L) / TICKS_PER_MS,
            reportContext = PlaybackReportContext(
                playMethod = if (isDirectPlay) PlaybackMethod.DIRECT_PLAY else PlaybackMethod.TRANSCODE,
                mediaSourceId = mediaSourceId,
                audioStreamIndex = mediaSource.defaultAudioStreamIndex,
                subtitleStreamIndex = defaultSubtitleIndex,
                playSessionId = playbackInfo.playSessionId,
            ),
            subtitles = subtitles,
            defaultSubtitleIndex = defaultSubtitleIndex,
        )
    }

    private fun externalSubtitles(
        mediaId: UUID,
        mediaSourceId: String,
        mediaSource: MediaSourceInfo,
        serverUrl: String,
        accessToken: String,
    ): List<CastSubtitle> = mediaSource.mediaStreams.orEmpty()
        .filter { it.type == MediaStreamType.SUBTITLE && it.deliveryMethod == SubtitleDeliveryMethod.EXTERNAL }
        .map { stream ->
            CastSubtitle(
                index = stream.index,
                language = stream.language,
                label = stream.displayTitle,
                forced = stream.isForced,
                url = "$serverUrl/Videos/$mediaId/$mediaSourceId/Subtitles/${stream.index}/0/Stream.vtt" +
                    "?api_key=$accessToken",
            )
        }

    private suspend fun pickDefaultSubtitle(
        baseItem: BaseItemDto,
        mediaId: UUID,
        mediaSource: MediaSourceInfo,
        subtitles: List<CastSubtitle>,
    ): Int? {
        if (subtitles.isEmpty()) return null
        val preferenceMediaId = when (baseItem.type) {
            BaseItemKind.EPISODE -> baseItem.seriesId ?: mediaId
            else -> mediaId
        }
        val preference = trackPreferencesRepository
            .getMediaPreferences(preferenceMediaId.toString())
            .first()
            .subtitlePreference
        if (preference != null) {
            if (preference.isOff) return null
            val preferred = subtitles.firstOrNull {
                it.language == preference.language && it.forced == preference.forced
            } ?: subtitles.firstOrNull { it.language == preference.language }
            if (preferred != null) return preferred.index
        } else {
            val language = settingsRepository.value(SettingsOptions.preferredSubtitleLanguage).first()
            if (language == SettingsOptions.SUBTITLES_OFF) return null
            val preferred = subtitles
                .filter { isSameLanguage(it.language, language) }
                .minByOrNull { it.forced }
            if (preferred != null) return preferred.index
        }
        return mediaSource.defaultSubtitleStreamIndex?.takeIf { index -> subtitles.any { it.index == index } }
    }

    private fun subtitleLabel(baseItem: BaseItemDto): String? {
        if (baseItem.type != BaseItemKind.EPISODE) return null
        val seasonNumber = baseItem.parentIndexNumber ?: return baseItem.name
        val episodeNumber = baseItem.indexNumber ?: return baseItem.name
        return "${episodeLabel(seasonNumber, episodeNumber)} · ${baseItem.name}"
    }

    private fun withApiKey(url: String, accessToken: String): String {
        if (url.contains("api_key=", ignoreCase = true) || url.contains("ApiKey=", ignoreCase = true)) {
            return url
        }
        val separator = if (url.contains('?')) '&' else '?'
        return "$url${separator}api_key=$accessToken"
    }

    private fun resolveUrl(serverUrl: String, url: String): String {
        if (
            url.startsWith("http://", ignoreCase = true) ||
            url.startsWith("https://", ignoreCase = true)
        ) {
            return url
        }
        return "$serverUrl/${url.trimStart('/')}"
    }

    private companion object {
        const val TAG = "CastMediaResolver"
        const val TICKS_PER_MS = 10_000L
        const val MIME_MP4 = "video/mp4"
        const val MIME_WEBM = "video/webm"
        const val MIME_HLS = "application/x-mpegURL"
    }
}
