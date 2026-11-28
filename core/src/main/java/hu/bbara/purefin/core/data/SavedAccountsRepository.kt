package hu.bbara.purefin.core.data

import hu.bbara.purefin.core.navigation.UuidSerializer
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class SavedAccount(
    val serverUrl: String,
    @Serializable(with = UuidSerializer::class)
    val userId: UUID,
    val userName: String,
    val accessToken: String,
    val serverName: String? = null,
) {
    val id: String get() = serverUrl + userId
}

interface SavedAccountsRepository {
    val accounts: Flow<List<SavedAccount>>
    suspend fun upsert(account: SavedAccount)
    suspend fun remove(serverUrl: String, userId: UUID)
}
