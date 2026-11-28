package hu.bbara.purefin.core.jellyfin

import hu.bbara.purefin.core.data.UserSessionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JellyfinAuthInterceptor @Inject constructor(
    private val userSessionRepository: UserSessionRepository
) : Interceptor {

    @Volatile
    private var cachedToken: String? = null

    @Volatile
    private var cachedServerUrl: String? = null

    init {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        userSessionRepository.accessToken
            .onEach { cachedToken = it }
            .launchIn(scope)
        userSessionRepository.serverUrl
            .onEach { cachedServerUrl = it }
            .launchIn(scope)
    }

    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        // Interceptors run on OkHttp background threads, so blocking on the first DataStore value is
        // acceptable when a request races the async cache fill.
        val serverUrl = cachedServerUrl
            ?: runBlocking { userSessionRepository.serverUrl.first() }
        val server = serverUrl.trim().toHttpUrlOrNull()
        if (server == null || !request.url.isSameHostAs(server)) {
            return chain.proceed(request)
        }
        val token = cachedToken
            ?: runBlocking { userSessionRepository.accessToken.first() }
        if (token.isEmpty()) {
            return chain.proceed(request)
        }
        return chain.proceed(request.newBuilder().addHeader("X-Emby-Token", token).build())
    }

    private fun HttpUrl.isSameHostAs(other: HttpUrl): Boolean =
        scheme == other.scheme && host.equals(other.host, ignoreCase = true) && port == other.port
}
