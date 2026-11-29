package hu.bbara.purefin.data.jellyfin

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import hu.bbara.purefin.core.data.AudioTrackChoice
import hu.bbara.purefin.core.data.MediaTrackChoices
import hu.bbara.purefin.core.data.MediaTrackChoicesRepository
import hu.bbara.purefin.core.data.NetworkMonitor
import hu.bbara.purefin.core.data.SubtitleTrackChoice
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
) : MediaTrackChoicesRepository {

    override suspend fun getTrackChoices(mediaId: UUID): MediaTrackChoices? {
        if (!networkMonitor.isOnline.first()) return null

        return try {
            val mediaSource = jellyfinApiClient.getItemInfo(mediaId)?.mediaSources?.firstOrNull()
                ?: return null
            val streams = mediaSource.mediaStreams.orEmpty()
            MediaTrackChoices(
                audio = streams
                    .filter { it.type == MediaStreamType.AUDIO }
                    .map { it.toAudioChoice(isDefault = it.index == mediaSource.defaultAudioStreamIndex || it.isDefault) },
                subtitles = streams
                    .filter { it.type == MediaStreamType.SUBTITLE }
                    .map { it.toSubtitleChoice(isDefault = it.index == mediaSource.defaultSubtitleStreamIndex || it.isDefault) },
            )
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            Timber.tag(TAG).w(error, "Unable to load track choices for $mediaId")
            null
        }
    }

    private fun MediaStream.toAudioChoice(isDefault: Boolean) = AudioTrackChoice(
        index = index,
        title = displayName("Audio"),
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
        title = displayName("Subtitle"),
        properties = SubtitleTrackProperties(
            language = normalizedLanguage(),
            forced = isForced,
        ),
        isDefault = isDefault,
    )

    private fun MediaStream.displayName(fallbackPrefix: String): String =
        displayTitle?.takeIf { it.isNotBlank() }
            ?: title?.takeIf { it.isNotBlank() }
            ?: language?.takeIf { it.isNotBlank() }
            ?: "$fallbackPrefix $index"

    /** ExoPlayer normalizes Format languages (e.g. "eng" to "en"); do the same so they compare equal. */
    @OptIn(UnstableApi::class)
    private fun MediaStream.normalizedLanguage(): String? =
        language?.takeIf { it.isNotBlank() }?.let { Util.normalizeLanguageCode(it) }

    private companion object {
        private const val TAG = "MediaTrackChoices"
    }
}
