package hu.bbara.purefin.data.jellyfin.session

import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

object UserSessionSerializer : Serializer<UserSession> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue: UserSession
        get() = UserSession(accessToken = "", url = "", loggedIn = false, userId = null, isOfflineMode = false)

    override suspend fun readFrom(input: InputStream): UserSession {
        try {
            return json.decodeFromString<UserSession>(
                input.readBytes().decodeToString()
            )
        } catch (_: SerializationException) {
            return defaultValue
        }
    }

    override suspend fun writeTo(t: UserSession, output: OutputStream) {
        output.write(
            json.encodeToString(UserSession.serializer(), t)
                .encodeToByteArray()
        )
    }


}
