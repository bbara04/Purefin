package hu.bbara.purefin.core.data

import hu.bbara.purefin.model.MediaKind
import kotlinx.coroutines.flow.Flow

/**
 * Access to a Seerr server, used to find and request media that is missing from the library.
 * The connection belongs to the signed-in Jellyfin user, so every account has its own.
 *
 * The one-shot functions throw [SeerrException] when they fail.
 */
interface SeerrRepository {
    /** Address of the connected Seerr server, or null when the current user has not connected one. */
    val serverUrl: Flow<String?>

    /** Signs in to the Seerr server at [url] with the current Jellyfin user, using Quick Connect. */
    suspend fun connect(url: String)

    suspend fun disconnect()

    /** Movies and series matching [query] that are not fully available in the library. */
    suspend fun search(query: String): List<SeerrMedia>

    /** Seasons of the series, without specials. */
    suspend fun getSeasons(seriesId: Int): List<SeerrSeason>

    /** Requests [media]. [seasons] is only used for series. */
    suspend fun request(media: SeerrMedia, seasons: List<Int> = emptyList())
}

data class SeerrMedia(
    /** TMDB id. */
    val id: Int,
    /** [MediaKind.MOVIE] or [MediaKind.SERIES]. */
    val type: MediaKind,
    val title: String,
    val year: String?,
    val overview: String?,
    val posterUrl: String?,
    val status: SeerrStatus,
)

data class SeerrSeason(
    val number: Int,
    val name: String,
    val episodeCount: Int,
    val status: SeerrStatus,
)

enum class SeerrStatus {
    NOT_REQUESTED,
    REQUESTED,
    PARTIALLY_AVAILABLE,
    AVAILABLE,
}

class SeerrException(val error: SeerrError, cause: Throwable? = null) : Exception(error.name, cause)

enum class SeerrError {
    /** The server could not be reached. */
    NETWORK,

    /** The address does not belong to a Seerr server. */
    NOT_SEERR,

    /** Seerr or Jellyfin refused the Quick Connect sign-in. */
    SIGN_IN_FAILED,

    /** The user is not allowed to request, or the quota is used up. */
    NOT_ALLOWED,

    /** The media or the seasons were already requested. */
    ALREADY_REQUESTED,

    UNKNOWN,
}
