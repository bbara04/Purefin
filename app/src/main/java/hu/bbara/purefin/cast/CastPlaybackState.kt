package hu.bbara.purefin.cast

import java.util.UUID

data class CastPlaybackState(
    val mediaId: UUID? = null,
    val title: String? = null,
    val subtitle: String? = null,
    val imageUrl: String? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val subtitleTracks: List<CastSubtitleTrack> = emptyList(),
    val activeSubtitleTrackId: Long? = null,
    val isEnded: Boolean = false,
)

data class CastSubtitleTrack(
    val id: Long,
    val label: String,
    val language: String?,
)

/** Emitted when a cast session ends so the UI can resume the item locally at [positionMs]. */
data class CastSessionEnd(
    val mediaId: UUID,
    val positionMs: Long,
)
