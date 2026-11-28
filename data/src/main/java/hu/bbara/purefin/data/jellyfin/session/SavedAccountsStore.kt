package hu.bbara.purefin.data.jellyfin.session

import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import hu.bbara.purefin.core.data.SavedAccount
import hu.bbara.purefin.core.data.SavedAccountsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import javax.inject.Inject

@Serializable
data class SavedAccounts(
    val accounts: List<SavedAccount> = emptyList()
)

object SavedAccountsSerializer : Serializer<SavedAccounts> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue: SavedAccounts
        get() = SavedAccounts()

    override suspend fun readFrom(input: InputStream): SavedAccounts {
        try {
            return json.decodeFromString<SavedAccounts>(
                input.readBytes().decodeToString()
            )
        } catch (_: SerializationException) {
            return defaultValue
        }
    }

    override suspend fun writeTo(t: SavedAccounts, output: OutputStream) {
        output.write(
            json.encodeToString(SavedAccounts.serializer(), t)
                .encodeToByteArray()
        )
    }
}

class DataStoreSavedAccountsRepository @Inject constructor(
    private val savedAccountsDataStore: DataStore<SavedAccounts>
) : SavedAccountsRepository {
    override val accounts: Flow<List<SavedAccount>> = savedAccountsDataStore.data
        .map { it.accounts }

    override suspend fun upsert(account: SavedAccount) {
        savedAccountsDataStore.updateData { saved ->
            saved.copy(accounts = saved.accounts.filterNot { it.id == account.id } + account)
        }
    }

    override suspend fun remove(serverUrl: String, userId: UUID) {
        savedAccountsDataStore.updateData { saved ->
            saved.copy(accounts = saved.accounts.filterNot { it.serverUrl == serverUrl && it.userId == userId })
        }
    }
}
