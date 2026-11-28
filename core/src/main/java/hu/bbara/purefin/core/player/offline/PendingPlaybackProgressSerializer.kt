package hu.bbara.purefin.core.player.offline

import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

object PendingPlaybackProgressSerializer : Serializer<PendingPlaybackProgresses> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue: PendingPlaybackProgresses
        get() = PendingPlaybackProgresses()

    override suspend fun readFrom(input: InputStream): PendingPlaybackProgresses {
        try {
            return json.decodeFromString<PendingPlaybackProgresses>(
                input.readBytes().decodeToString()
            )
        } catch (_: SerializationException) {
            return defaultValue
        }
    }

    override suspend fun writeTo(t: PendingPlaybackProgresses, output: OutputStream) {
        output.write(
            json.encodeToString(PendingPlaybackProgresses.serializer(), t)
                .encodeToByteArray()
        )
    }
}
