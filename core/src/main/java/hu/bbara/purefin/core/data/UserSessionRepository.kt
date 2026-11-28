package hu.bbara.purefin.core.data

import kotlinx.coroutines.flow.Flow
import java.util.UUID

interface UserSessionRepository {
    val serverUrl: Flow<String>
    suspend fun setServerUrl(serverUrl: String)

    val accessToken: Flow<String>
    suspend fun setAccessToken(accessToken: String)

    val userId: Flow<UUID?>
    suspend fun setUserId(userId: UUID?)
    suspend fun getUserId(): UUID?

    val isLoggedIn: Flow<Boolean>
    suspend fun saveSession(serverUrl: String, userId: UUID, accessToken: String)

    suspend fun setLoggedIn(isLoggedIn: Boolean)
    suspend fun logout()

    val isOfflineMode: Flow<Boolean>
}
