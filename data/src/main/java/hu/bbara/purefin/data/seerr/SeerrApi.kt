package hu.bbara.purefin.data.seerr

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Headers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okio.BufferedSink
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class SeerrResponse(
    val code: Int,
    val body: String,
    val headers: Headers,
    /** Address the response came from, after redirects. */
    val url: HttpUrl
)

/**
 * HTTP calls of the Seerr API. It has its own client, because the Jellyfin one carries the Jellyfin token.
 */
internal class SeerrApi {
    val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val redirectingClient = client.newBuilder()
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    // A one-shot body is not resent, so a pooled connection the server has already closed would fail the call.
    private val freshConnectionClient = client.newBuilder()
        .connectionPool(ConnectionPool(0, 1, TimeUnit.SECONDS))
        .build()

    suspend fun publicSettings(baseUrl: String): SeerrResponse =
        execute(redirectingClient, Request.Builder().url(url(baseUrl, SETTINGS_PATH)).build())

    suspend fun initiateQuickConnect(baseUrl: String): SeerrResponse =
        execute(client, post(url(baseUrl, "api/v1/auth/jellyfin/quickconnect/initiate"), "{}"))

    suspend fun authenticateQuickConnect(baseUrl: String, secret: String): SeerrResponse {
        val body = json.encodeToString(QuickConnectAuthenticateDto.serializer(), QuickConnectAuthenticateDto(secret))
        return execute(client, post(url(baseUrl, "api/v1/auth/jellyfin/quickconnect/authenticate"), body))
    }

    suspend fun me(session: SeerrSession): SeerrResponse =
        execute(client, get(session, url(session.serverUrl, "api/v1/auth/me")))

    suspend fun logout(session: SeerrSession): SeerrResponse {
        val request = post(url(session.serverUrl, "api/v1/auth/logout"), "{}")
            .newBuilder()
            .header("Cookie", session.cookie)
            .build()
        return execute(client, request)
    }

    suspend fun search(session: SeerrSession, query: String): SeerrResponse {
        // Seerr rejects unencoded reserved characters and "+" as a space.
        val encodedQuery = URLEncoder.encode(query, "UTF-8")
            .replace("+", "%20")
            .replace("*", "%2A")
        val url = url(session.serverUrl, "api/v1/search")
            .newBuilder()
            .addEncodedQueryParameter("query", encodedQuery)
            .addQueryParameter("page", "1")
            .build()
        return execute(client, get(session, url))
    }

    suspend fun series(session: SeerrSession, seriesId: Int): SeerrResponse =
        execute(client, get(session, url(session.serverUrl, "api/v1/tv/$seriesId")))

    suspend fun createRequest(session: SeerrSession, request: CreateRequestDto): SeerrResponse {
        val body = json.encodeToString(CreateRequestDto.serializer(), request)
        val httpRequest = Request.Builder()
            .url(url(session.serverUrl, "api/v1/request"))
            .post(OneShotBody(body.toRequestBody("application/json".toMediaType())))
            .header("Cookie", session.cookie)
            .build()
        return execute(freshConnectionClient, httpRequest)
    }

    private fun url(baseUrl: String, path: String): HttpUrl =
        baseUrl.toHttpUrl().newBuilder().addPathSegments(path).build()

    private fun get(session: SeerrSession, url: HttpUrl): Request =
        Request.Builder()
            .url(url)
            .header("Cookie", session.cookie)
            .build()

    private fun post(url: HttpUrl, body: String): Request =
        Request.Builder()
            .url(url)
            .post(body.toRequestBody("application/json".toMediaType()))
            .build()

    private suspend fun execute(client: OkHttpClient, request: Request): SeerrResponse =
        withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                val call = client.newCall(request)
                continuation.invokeOnCancellation { call.cancel() }
                call.enqueue(object : Callback {
                    override fun onFailure(call: Call, e: IOException) {
                        continuation.resumeWithException(e)
                    }

                    override fun onResponse(call: Call, response: Response) {
                        try {
                            val result = response.use {
                                SeerrResponse(
                                    code = it.code,
                                    body = it.body.string(),
                                    headers = it.headers,
                                    url = it.request.url
                                )
                            }
                            continuation.resume(result)
                        } catch (e: IOException) {
                            continuation.resumeWithException(e)
                        }
                    }
                })
            }
        }

    companion object {
        const val SETTINGS_PATH = "api/v1/settings/public"
    }
}

@Serializable
internal data class PublicSettingsDto(
    val initialized: Boolean = false
)

@Serializable
internal data class QuickConnectInitiateDto(
    val code: String? = null,
    val secret: String? = null
)

@Serializable
internal data class QuickConnectAuthenticateDto(
    val secret: String
)

@Serializable
internal data class SearchResponseDto(
    val results: List<JsonElement> = emptyList()
)

@Serializable
internal data class SearchResultDto(
    val id: Int,
    val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    val releaseDate: String? = null,
    val firstAirDate: String? = null,
    val overview: String? = null,
    val posterPath: String? = null,
    val mediaInfo: MediaInfoDto? = null
)

@Serializable
internal data class SeriesDto(
    val seasons: List<SeasonDto> = emptyList(),
    val mediaInfo: MediaInfoDto? = null
)

@Serializable
internal data class SeasonDto(
    val seasonNumber: Int,
    val name: String? = null,
    val episodeCount: Int = 0
)

@Serializable
internal data class MediaInfoDto(
    val status: Int? = null,
    val seasons: List<SeasonStatusDto> = emptyList(),
    val requests: List<MediaRequestDto> = emptyList()
)

@Serializable
internal data class SeasonStatusDto(
    val seasonNumber: Int? = null,
    val status: Int? = null
)

@Serializable
internal data class MediaRequestDto(
    val status: Int? = null,
    val is4k: Boolean = false,
    val seasons: List<SeasonStatusDto> = emptyList()
)

@Serializable
internal data class CreateRequestDto(
    val mediaType: String,
    val mediaId: Int,
    val seasons: List<Int>? = null
)

/** Keeps OkHttp from sending the body again, so a request is never created twice. */
private class OneShotBody(private val delegate: RequestBody) : RequestBody() {
    override fun contentType() = delegate.contentType()
    override fun contentLength() = delegate.contentLength()
    override fun isOneShot() = true
    override fun writeTo(sink: BufferedSink) = delegate.writeTo(sink)
}
