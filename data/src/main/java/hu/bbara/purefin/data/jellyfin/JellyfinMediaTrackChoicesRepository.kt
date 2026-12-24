package hu.bbara.purefin.data.jellyfin

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import hu.bbara.purefin.core.data.AudioTrackChoice
import hu.bbara.purefin.core.data.MediaTrackChoices
import hu.bbara.purefin.core.data.MediaTrackChoicesRepository
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.SubtitleTrackChoice
import hu.bbara.purefin.core.player.TrackLabelFormatter
import hu.bbara.purefin.core.player.isSameLanguage
import hu.bbara.purefin.core.settings.SettingsOptions
import hu.bbara.purefin.core.settings.SettingsRepository
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import hu.bbara.purefin.model.AudioTrackProperties
import hu.bbara.purefin.model.SubtitleTrackProperties
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import org.jellyfin.sdk.model.api.MediaStream
import org.jellyfin.sdk.model.api.MediaStreamType
import timber.log.Timber
import java.util.UUID
import javax.inject.Inject

class JellyfinMediaTrackChoicesRepository @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val networkMonitor: NetworkMonitor,
    private val trackLabelFormatter: TrackLabelFormatter,
    private val settingsRepository: SettingsRepository,
) : MediaTrackChoicesRepository {

    override suspend fun getTrackChoices(mediaId: UUID): MediaTrackChoices? {
        if (!networkMonitor.isOnline.first()) return null

        return try {
            val mediaSource = jellyfinApiClient.getItemInfo(mediaId)?.mediaSources?.firstOrNull()
                ?: return null
            val streams = mediaSource.mediaStreams.orEmpty()
            val audio = streams.filter { it.type == MediaStreamType.AUDIO }
            val subtitles = streams.filter { it.type == MediaStreamType.SUBTITLE }
            val defaultAudio = defaultAudio(audio, mediaSource.defaultAudioStreamIndex)
            val defaultSubtitle = defaultSubtitle(subtitles)
            MediaTrackChoices(
                audio = audio.map { it.toAudioChoice(isDefault = it == defaultAudio) },
                subtitles = subtitles.map { it.toSubtitleChoice(isDefault = it == defaultSubtitle) },
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.tag(TAG).w(error, "Unable to load track choices for $mediaId")
            null
        }
    }

    /** Follows the preferred language setting the same way as the player. */
    private suspend fun defaultAudio(streams: List<MediaStream>, serverDefaultIndex: Int?): MediaStream? {
        val default = streams.firstOrNull { it.index == serverDefaultIndex || it.isDefault }
        val language = settingsRepository.value(SettingsOptions.preferredAudioLanguage).first()
        if (language == SettingsOptions.NO_PREFERRED_LANGUAGE) return default
        if (default != null && isSameLanguage(default.language, language)) return default
        return streams.firstOrNull { isSameLanguage(it.language, language) } ?: default
    }

    /** Follows the preferred language setting the same way as the player. */
    private suspend fun defaultSubtitle(streams: List<MediaStream>): MediaStream? {
        // The player only turns on flagged subtitles, not the ones the server would pick.
        val default = streams.firstOrNull { it.isDefault }
        val language = settingsRepository.value(SettingsOptions.preferredSubtitleLanguage).first()
        if (language == SettingsOptions.NO_PREFERRED_LANGUAGE) return default
        if (language == SettingsOptions.SUBTITLES_OFF) return null
        if (default != null && !default.isForced && isSameLanguage(default.language, language)) return default
        // Full subtitles win over forced ones.
        return streams
            .filter { isSameLanguage(it.language, language) }
            .minByOrNull { it.isForced }
            ?: default
    }

    private fun MediaStream.toAudioChoice(isDefault: Boolean) = AudioTrackChoice(
        index = index,
        title = trackLabelFormatter.audio(
            language = language,
            title = title,
            // DTS-HD is only told apart from DTS by the profile.
            codec = listOfNotNull(codec, profile.takeIf { codec.equals("dts", ignoreCase = true) })
                .joinToString(" "),
            channelCount = channels,
        ),
        // The label is left out on purpose: ExoPlayer builds its own label from the container
        // title plus codec details, so it never equals the Jellyfin display title.
        properties = AudioTrackProperties(
            language = normalizedLanguage(),
            channelCount = channels,
        ),
        isDefault = isDefault,
    )

    private fun MediaStream.toSubtitleChoice(isDefault: Boolean) = SubtitleTrackChoice(
        index = index,
        title = trackLabelFormatter.subtitle(
            language = language,
            title = title,
            codec = codec,
            forced = isForced,
            external = isExternal,
            hearingImpaired = isHearingImpaired,
        ),
        properties = SubtitleTrackProperties(
            language = normalizedLanguage(),
            forced = isForced,
        ),
        isDefault = isDefault,
    )

    /** ExoPlayer normalizes Format languages (e.g. "eng" to "en"); do the same so they compare equal. */
    @OptIn(UnstableApi::class)
    private fun MediaStream.normalizedLanguage(): String? =
        language?.takeIf { it.isNotBlank() }?.let { Util.normalizeLanguageCode(it) }

    private companion object {
        private const val TAG = "MediaTrackChoices"
    }
}
