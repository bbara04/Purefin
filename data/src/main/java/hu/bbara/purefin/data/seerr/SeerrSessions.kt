package hu.bbara.purefin.data.seerr

import androidx.datastore.core.Serializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

/** Seerr sessions of the Jellyfin users, keyed by "<jellyfinServerUrl>|<userId>". */
@Serializable
data class SeerrSessions(
    val sessions: Map<String, SeerrSession> = emptyMap()
)

@Serializable
data class SeerrSession(
    val serverUrl: String,
    val cookie: String
)

object SeerrSessionsSerializer : Serializer<SeerrSessions> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue: SeerrSessions
        get() = SeerrSessions()

    override suspend fun readFrom(input: InputStream): SeerrSessions {
        try {
            return json.decodeFromString<SeerrSessions>(
                input.readBytes().decodeToString()
            )
        } catch (_: SerializationException) {
            return defaultValue
        }
    }

    override suspend fun writeTo(t: SeerrSessions, output: OutputStream) {
        output.write(
            json.encodeToString(SeerrSessions.serializer(), t)
                .encodeToByteArray()
        )
    }
}
