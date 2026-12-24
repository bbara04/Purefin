package hu.bbara.purefin.data.jellyfin.session

import hu.bbara.purefin.core.data.AuthenticationRepository
import hu.bbara.purefin.core.data.JellyfinServerCandidate
import hu.bbara.purefin.core.data.LoginResult
import hu.bbara.purefin.core.data.QuickConnectSession
import hu.bbara.purefin.core.data.SavedAccount
import hu.bbara.purefin.core.data.SavedAccountsRepository
import hu.bbara.purefin.core.data.UserSessionRepository
import hu.bbara.purefin.data.jellyfin.client.JellyfinApiClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import org.jellyfin.sdk.api.client.exception.InvalidStatusException
import org.jellyfin.sdk.api.client.exception.SecureConnectionException
import org.jellyfin.sdk.api.client.exception.TimeoutException
import org.jellyfin.sdk.model.api.AuthenticationResult
import timber.log.Timber
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class JellyfinAuthenticationRepository @Inject constructor(
    private val jellyfinApiClient: JellyfinApiClient,
    private val userSessionRepository: UserSessionRepository,
    private val savedAccountsRepository: SavedAccountsRepository,
) : AuthenticationRepository {
    override fun discoverServers(): Flow<JellyfinServerCandidate> =
        jellyfinApiClient.discoverServers()

    override suspend fun findServer(input: String): JellyfinServerCandidate? =
        runCatching { jellyfinApiClient.findServer(input) }
            .onFailure { Timber.tag(TAG).e(it, "Server search failed") }
            .getOrNull()

    override suspend fun isQuickConnectEnabled(url: String): Boolean =
        runCatching { jellyfinApiClient.isQuickConnectEnabled(url) }
            .onFailure { Timber.tag(TAG).e(it, "Quick Connect check failed") }
            .getOrDefault(false)

    override suspend fun initiateQuickConnect(url: String): QuickConnectSession? =
        runCatching { jellyfinApiClient.initiateQuickConnect(url) }
            .onFailure { Timber.tag(TAG).e(it, "Quick Connect initiation failed") }
            .getOrNull()

    override suspend fun getQuickConnectState(url: String, secret: String): QuickConnectSession? =
        runCatching { jellyfinApiClient.getQuickConnectState(url, secret) }
            .onFailure { Timber.tag(TAG).e(it, "Quick Connect state check failed") }
            .getOrNull()

    override suspend fun authorizeQuickConnect(code: String): Boolean =
        runCatching { jellyfinApiClient.authorizeQuickConnect(code) }
            .onFailure { Timber.tag(TAG).e(it, "Quick Connect authorization failed") }
            .getOrDefault(false)

    override suspend fun login(url: String, username: String, password: String): LoginResult {
        return try {
            val authResult = jellyfinApiClient.authenticate(url = url, username = username, password = password)
                ?: return LoginResult.FAILED
            saveAuthenticationResult(url, authResult)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Login failed")
            e.toLoginResult()
        }
    }

    override suspend fun loginWithQuickConnect(url: String, secret: String): LoginResult {
        return try {
            val authResult = jellyfinApiClient.authenticateWithQuickConnect(url = url, secret = secret)
                ?: return LoginResult.FAILED
            saveAuthenticationResult(url, authResult)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.tag(TAG).e(e, "Quick Connect login failed")
            e.toLoginResult()
        }
    }

    private fun Exception.toLoginResult(): LoginResult = when {
        this is InvalidStatusException ->
            if (status == HTTP_UNAUTHORIZED) LoginResult.INVALID_CREDENTIALS else LoginResult.FAILED
        this is TimeoutException || this is SecureConnectionException -> LoginResult.SERVER_UNREACHABLE
        generateSequence<Throwable>(this) { it.cause }.any { it is IOException } -> LoginResult.SERVER_UNREACHABLE
        else -> LoginResult.FAILED
    }

    override suspend fun getServerName(): String? =
        runCatching { jellyfinApiClient.getServerName() }
            .onFailure { Timber.tag(TAG).e(it, "Server name lookup failed") }
            .getOrNull()

    override suspend fun getCurrentUserName(): String? =
        runCatching { jellyfinApiClient.getCurrentUserName() }
            .onFailure { Timber.tag(TAG).e(it, "Current user lookup failed") }
            .getOrNull()

    private suspend fun saveAuthenticationResult(url: String, authResult: AuthenticationResult): LoginResult {
        val token = authResult.accessToken ?: return LoginResult.FAILED
        val userId = authResult.user?.id ?: return LoginResult.FAILED

        userSessionRepository.saveSession(
            serverUrl = url.trim(),
            userId = userId,
            accessToken = token
        )
        val serverUrl = url.trim()
        savedAccountsRepository.upsert(
            SavedAccount(
                serverUrl = serverUrl,
                userId = userId,
                userName = authResult.user?.name ?: userId.toString(),
                accessToken = token,
                serverName = getServerName(),
            )
        )
        return LoginResult.SUCCESS
    }

    private companion object {
        private const val TAG = "JellyfinAuthRepo"
        private const val HTTP_UNAUTHORIZED = 401
    }
}
