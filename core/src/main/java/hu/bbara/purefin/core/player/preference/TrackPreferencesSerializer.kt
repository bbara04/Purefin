package hu.bbara.purefin.core.player.preference

import androidx.datastore.core.Serializer
import hu.bbara.purefin.model.TrackPreferences
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

object TrackPreferencesSerializer : Serializer<TrackPreferences> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue: TrackPreferences
        get() = TrackPreferences()

    override suspend fun readFrom(input: InputStream): TrackPreferences {
        try {
            return json.decodeFromString<TrackPreferences>(
                input.readBytes().decodeToString()
            )
        } catch (_: SerializationException) {
            return defaultValue
        }
    }

    override suspend fun writeTo(t: TrackPreferences, output: OutputStream) {
        output.write(
            json.encodeToString(TrackPreferences.serializer(), t)
                .encodeToByteArray()
        )
    }
}
