package hu.bbara.purefin.data.offline.cache

import androidx.datastore.core.Serializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

object HomeCacheSerializer : Serializer<HomeCache> {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    override val defaultValue: HomeCache
        get() = HomeCache()

    override suspend fun readFrom(input: InputStream): HomeCache {
        try {
            return json.decodeFromString<HomeCache>(
                input.readBytes().decodeToString()
            )
        } catch (_: SerializationException) {
            return defaultValue
        }
    }

    override suspend fun writeTo(t: HomeCache, output: OutputStream) {
        output.write(
            json.encodeToString(HomeCache.serializer(), t)
                .encodeToByteArray()
        )
    }
}
