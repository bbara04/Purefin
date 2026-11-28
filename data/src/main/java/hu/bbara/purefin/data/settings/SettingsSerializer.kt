package hu.bbara.purefin.data.settings

import androidx.datastore.core.Serializer
import hu.bbara.purefin.model.Settings
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

object SettingsSerializer : Serializer<Settings> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue: Settings
        get() = Settings()

    override suspend fun readFrom(input: InputStream): Settings {
        try {
            return json.decodeFromString<Settings>(
                input.readBytes().decodeToString()
            )
        } catch (_: SerializationException) {
            return defaultValue
        }
    }

    override suspend fun writeTo(t: Settings, output: OutputStream) {
        output.write(
            json.encodeToString(Settings.serializer(), t)
                .encodeToByteArray()
        )
    }
}
