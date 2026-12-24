package hu.bbara.purefin.data.seerr

import android.content.Context
import androidx.datastore.core.DataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import hu.bbara.purefin.core.data.AuthenticationRepository
import hu.bbara.purefin.core.data.SeerrError
import hu.bbara.purefin.core.data.SeerrException
import hu.bbara.purefin.core.data.SeerrMedia
import hu.bbara.purefin.core.data.SeerrRepository
import hu.bbara.purefin.core.data.SeerrSeason
import hu.bbara.purefin.core.data.SeerrStatus
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.core.download.R
import hu.bbara.purefin.model.MediaKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.JsonElement
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import timber.log.Timber
import java.io.IOException
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SeerrRepositoryImpl @Inject constructor(
    private val seerrSessionsDataStore: DataStore<SeerrSessions>,
    private val userSessionRepository: UserSessionRepository,
    private val authenticationRepository: AuthenticationRepository,
    @ApplicationContext private val context: Context,
) : SeerrRepository {
    private val api = SeerrApi()
    private val renewMutex = Mutex()

    override val serverUrl: Flow<String?> = combine(
        userSessionRepository.serverUrl,
        userSessionRepository.userId,
        seerrSessionsDataStore.data,
    ) { jellyfinUrl, userId, saved ->
        userId?.let { saved.sessions[sessionKey(jellyfinUrl, it)]?.serverUrl }
    }.distinctUntilChanged()

    override suspend fun connect(url: String): Unit = mapErrors {
        val key = currentKey() ?: throw SeerrException(SeerrError.UNKNOWN)
        try {
            val session = signIn(findServer(url))
            if (currentKey() != key) throw SeerrException(SeerrError.SIGN_IN_FAILED)
            seerrSessionsDataStore.updateData {
                it.copy(sessions = it.sessions + (key to session))
            }
            Unit
        } catch (_: SerializationException) {
            throw SeerrException(SeerrError.NOT_SEERR)
        }
    }

    override suspend fun disconnect(): Unit = mapErrors {
        val key = currentKey() ?: return@mapErrors
        var removed: SeerrSession? = null
        seerrSessionsDataStore.updateData {
            removed = it.sessions[key]
            it.copy(sessions = it.sessions - key)
        }
        val session = removed ?: return@mapErrors
        try {
            api.logout(session)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).w(e, "Seerr logout failed")
        }
    }

    override suspend fun search(query: String): List<SeerrMedia> = mapErrors {
        val key = currentKey()
        if (key == null || storedSession(key) == null) return@mapErrors emptyList()
        val response = authorized(key) { api.search(it, query) }
        if (response.code != 200) throw SeerrException(SeerrError.UNKNOWN)
        api.json.decodeFromString(SearchResponseDto.serializer(), response.body)
            .results
            .mapNotNull { toMedia(it) }
    }

    override suspend fun getSeasons(seriesId: Int): List<SeerrSeason> = mapErrors {
        val key = currentKey() ?: throw SeerrException(SeerrError.UNKNOWN)
        val response = authorized(key) { api.series(it, seriesId) }
        if (response.code != 200) throw SeerrException(SeerrError.UNKNOWN)
        toSeasons(api.json.decodeFromString(SeriesDto.serializer(), response.body))
    }

    override suspend fun request(media: SeerrMedia, seasons: List<Int>): Unit = mapErrors {
        val body = when (media.type) {
            MediaKind.MOVIE -> CreateRequestDto(mediaType = "movie", mediaId = media.id)
            MediaKind.SERIES -> CreateRequestDto(mediaType = "tv", mediaId = media.id, seasons = seasons)
            else -> throw SeerrException(SeerrError.UNKNOWN)
        }
        val key = currentKey() ?: throw SeerrException(SeerrError.UNKNOWN)
        when (authorized(key) { api.createRequest(it, body) }.code) {
            201 -> Unit
            202, 409 -> throw SeerrException(SeerrError.ALREADY_REQUESTED)
            403 -> throw SeerrException(SeerrError.NOT_ALLOWED)
            else -> throw SeerrException(SeerrError.UNKNOWN)
        }
    }

    /** Checks that [input] is a Seerr server and returns its base address. */
    private suspend fun findServer(input: String): String {
        val trimmed = input.trim()
        val withScheme = if ("://" in trimmed) trimmed else "https://$trimmed"
        val baseUrl = withScheme.trimEnd('/').removeSuffix("/api/v1").trimEnd('/')
        if (baseUrl.toHttpUrlOrNull() == null) throw SeerrException(SeerrError.NOT_SEERR)

        val response = api.publicSettings(baseUrl)
        val suffix = "/${SeerrApi.SETTINGS_PATH}"
        if (response.code != 200 ||
            !response.url.encodedPath.endsWith(suffix) ||
            !api.json.decodeFromString(PublicSettingsDto.serializer(), response.body).initialized
        ) {
            throw SeerrException(SeerrError.NOT_SEERR)
        }
        return response.url.newBuilder()
            .encodedPath(response.url.encodedPath.removeSuffix(suffix).ifEmpty { "/" })
            .query(null)
            .build()
            .toString()
            .trimEnd('/')
    }

    /** Signs in with the current Jellyfin user. The session is not saved. */
    private suspend fun signIn(baseUrl: String): SeerrSession {
        val initiateResponse = api.initiateQuickConnect(baseUrl)
        if (initiateResponse.code !in 200..299) throw SeerrException(SeerrError.SIGN_IN_FAILED)
        val quickConnect = api.json.decodeFromString(QuickConnectInitiateDto.serializer(), initiateResponse.body)
        val code = quickConnect.code
        val secret = quickConnect.secret
        if (code.isNullOrEmpty() || !code.all { it in '0'..'9' } || secret.isNullOrEmpty()) {
            throw SeerrException(SeerrError.SIGN_IN_FAILED)
        }

        val authorized = authenticationRepository.authorizeQuickConnect(code)
        currentCoroutineContext().ensureActive()
        if (!authorized) throw SeerrException(SeerrError.SIGN_IN_FAILED)

        val response = api.authenticateQuickConnect(baseUrl, secret)
        val cookie = response.headers.values("Set-Cookie")
            .lastOrNull { it.startsWith("$SESSION_COOKIE=") }
            ?.substringBefore(';')
        if (response.code != 200 || cookie == null || cookie == "$SESSION_COOKIE=") {
            throw SeerrException(SeerrError.SIGN_IN_FAILED)
        }
        return SeerrSession(serverUrl = baseUrl, cookie = cookie)
    }

    /** Runs [call] with the saved session, signing in again once if it has expired. */
    private suspend fun authorized(
        key: String,
        call: suspend (SeerrSession) -> SeerrResponse
    ): SeerrResponse {
        val session = storedSession(key) ?: throw SeerrException(SeerrError.UNKNOWN)
        val response = call(session)
        if (response.code != 401 && response.code != 403) return response

        if (api.me(session).code == 200) {
            if (response.code == 403) throw SeerrException(SeerrError.NOT_ALLOWED)
            return response
        }

        val retried = call(renew(key, session))
        if (retried.code == 403) throw SeerrException(SeerrError.NOT_ALLOWED)
        return retried
    }

    private suspend fun renew(key: String, expired: SeerrSession): SeerrSession = renewMutex.withLock {
        val current = storedSession(key) ?: throw SeerrException(SeerrError.UNKNOWN)
        if (current.cookie != expired.cookie) return@withLock current
        if (currentKey() != key) throw SeerrException(SeerrError.UNKNOWN)

        val renewed = signIn(current.serverUrl)
        if (currentKey() != key) throw SeerrException(SeerrError.SIGN_IN_FAILED)
        // A disconnect in the meantime wins over the renewal.
        val saved = seerrSessionsDataStore.updateData {
            if (it.sessions[key] == current) it.copy(sessions = it.sessions + (key to renewed)) else it
        }
        saved.sessions[key] ?: throw SeerrException(SeerrError.UNKNOWN)
    }

    private suspend fun currentKey(): String? {
        val userId = userSessionRepository.getUserId() ?: return null
        return sessionKey(userSessionRepository.serverUrl.first(), userId)
    }

    private fun sessionKey(jellyfinUrl: String, userId: UUID): String = "$jellyfinUrl|$userId"

    private suspend fun storedSession(key: String): SeerrSession? =
        seerrSessionsDataStore.data.first().sessions[key]

    private fun toMedia(element: JsonElement): SeerrMedia? {
        val result = try {
            api.json.decodeFromJsonElement(SearchResultDto.serializer(), element)
        } catch (_: IllegalArgumentException) {
            Timber.tag(TAG).w("Skipping malformed search result")
            return null
        }
        val type = when (result.mediaType) {
            "movie" -> MediaKind.MOVIE
            "tv" -> MediaKind.SERIES
            else -> return null
        }
        val mediaStatus = result.mediaInfo?.status
        val status = toStatus(mediaStatus)
        if (status == SeerrStatus.AVAILABLE || mediaStatus == MEDIA_BLOCKLISTED) return null
        val title = if (type == MediaKind.MOVIE) result.title else result.name
        if (title.isNullOrBlank()) return null
        val date = if (type == MediaKind.MOVIE) result.releaseDate else result.firstAirDate
        return SeerrMedia(
            id = result.id,
            type = type,
            title = title,
            year = date?.take(4)?.takeIf { year -> year.length == 4 && year.all { it.isDigit() } },
            overview = result.overview,
            posterUrl = result.posterPath?.let { "$POSTER_BASE_URL$it" },
            status = status,
        )
    }

    private fun toSeasons(series: SeriesDto): List<SeerrSeason> {
        val statuses = series.mediaInfo?.seasons.orEmpty().associate { it.seasonNumber to it.status }
        val requested = series.mediaInfo?.requests.orEmpty()
            .filter { !it.is4k && (it.status == REQUEST_PENDING || it.status == REQUEST_APPROVED) }
            .flatMap { request -> request.seasons.map { it.seasonNumber } }
            .toSet()
        return series.seasons
            .filter { it.seasonNumber != 0 }
            .map { season ->
                var status = toStatus(statuses[season.seasonNumber])
                if (status == SeerrStatus.NOT_REQUESTED && season.seasonNumber in requested) {
                    status = SeerrStatus.REQUESTED
                }
                SeerrSeason(
                    number = season.seasonNumber,
                    name = season.name?.takeIf { it.isNotBlank() } ?: context.getString(R.string.media_season_number, season.seasonNumber),
                    episodeCount = season.episodeCount,
                    status = status,
                )
            }
            .sortedBy { it.number }
    }

    private fun toStatus(mediaStatus: Int?): SeerrStatus = when (mediaStatus) {
        2, 3 -> SeerrStatus.REQUESTED
        4 -> SeerrStatus.PARTIALLY_AVAILABLE
        5 -> SeerrStatus.AVAILABLE
        else -> SeerrStatus.NOT_REQUESTED
    }

    private inline fun <T> mapErrors(block: () -> T): T =
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: SeerrException) {
            throw e
        } catch (e: IOException) {
            throw SeerrException(SeerrError.NETWORK, e)
        } catch (e: Exception) {
            // The cause is left out on purpose: parser messages can quote the response.
            Timber.tag(TAG).w("Seerr call failed: %s", e.javaClass.simpleName)
            throw SeerrException(SeerrError.UNKNOWN)
        }

    private companion object {
        private const val TAG = "SeerrRepository"
        private const val SESSION_COOKIE = "connect.sid"
        private const val POSTER_BASE_URL = "https://image.tmdb.org/t/p/w500"
        private const val MEDIA_BLOCKLISTED = 6
        private const val REQUEST_PENDING = 1
        private const val REQUEST_APPROVED = 2
    }
}
