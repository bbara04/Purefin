package hu.bbara.purefin.core.data

import hu.bbara.purefin.model.AudioTrackProperties
import hu.bbara.purefin.model.MediaTrackPreferences
import hu.bbara.purefin.model.SubtitleTrackProperties
import java.util.UUID

/**
 * Loads the audio and subtitle tracks a media item offers, so the detail screens can
 * let the user pick them before playback starts.
 */
interface MediaTrackChoicesRepository {
    /**
     * Returns the selectable tracks of [mediaId], or null when they cannot be loaded
     * (offline, not signed in, request failure).
     */
    suspend fun getTrackChoices(mediaId: UUID): MediaTrackChoices?
}

data class MediaTrackChoices(
    val audio: List<AudioTrackChoice>,
    val subtitles: List<SubtitleTrackChoice>,
)

data class AudioTrackChoice(
    val index: Int,
    val title: String,
    val properties: AudioTrackProperties,
    val isDefault: Boolean,
)

data class SubtitleTrackChoice(
    val index: Int,
    val title: String,
    val properties: SubtitleTrackProperties,
    val isDefault: Boolean,
)

/** The currently selected tracks. A null [subtitle] means subtitles are off. */
data class MediaTrackSelection(
    val audio: AudioTrackChoice? = null,
    val subtitle: SubtitleTrackChoice? = null,
)

/**
 * Resolves the selection the player will end up with: the saved preference when it matches
 * a track (same language rules as the player's TrackMatcher), otherwise the server default.
 */
fun MediaTrackChoices.resolveSelection(preferences: MediaTrackPreferences): MediaTrackSelection {
    val audioPreference = preferences.audioPreference
    val matchedAudio = audioPreference?.language?.let { language ->
        audio.firstOrNull { it.properties.language == language && it.properties.channelCount == audioPreference.channelCount }
            ?: audio.firstOrNull { it.properties.language == language }
    }

    val subtitlePreference = preferences.subtitlePreference
    val selectedSubtitle = when {
        subtitlePreference?.isOff == true -> null
        else -> subtitlePreference?.language?.let { language ->
            subtitles.firstOrNull { it.properties.language == language && it.properties.forced == subtitlePreference.forced }
                ?: subtitles.firstOrNull { it.properties.language == language }
        } ?: subtitles.firstOrNull { it.isDefault }
    }

    return MediaTrackSelection(
        audio = matchedAudio ?: audio.firstOrNull { it.isDefault } ?: audio.firstOrNull(),
        subtitle = selectedSubtitle,
    )
}
