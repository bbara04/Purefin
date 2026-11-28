package hu.bbara.purefin.core.data

import java.util.UUID

interface CastMediaRepository {
    /**
     * Resolves [mediaId] into a stream a Cast receiver can fetch without extra headers.
     * Returns null when the server is unreachable or the app is offline.
     */
    suspend fun getCastMedia(mediaId: UUID): CastMedia?
}

/**
 * A media item that a Cast receiver can load on its own: every URL is absolute and carries
 * its own authentication, because the receiver cannot send custom headers.
 */
data class CastMedia(
    val mediaId: UUID,
    val url: String,
    val mimeType: String,
    val title: String,
    val subtitle: String?,
    val imageUrl: String?,
    val runtimeMs: Long,
    val resumePositionMs: Long,
    val reportContext: PlaybackReportContext,
    val subtitles: List<CastSubtitle>,
    val defaultSubtitleIndex: Int?,
)

/** An external text subtitle delivered as WebVTT. [index] is the Jellyfin stream index. */
data class CastSubtitle(
    val index: Int,
    val language: String?,
    val label: String?,
    val forced: Boolean,
    val url: String,
)
