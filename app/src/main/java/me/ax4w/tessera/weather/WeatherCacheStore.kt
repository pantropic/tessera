// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import java.io.InputStream
import java.io.OutputStream
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** The weather cache, in its own small file so weather updates never touch the settings. */
internal val Context.weatherCacheStore: DataStore<WeatherCache> by dataStore(
    fileName = "weather_cache.json",
    serializer = WeatherCacheSerializer,
    // A corrupt cache is just dropped; the next refresh rebuilds it.
    corruptionHandler = ReplaceFileCorruptionHandler { WeatherCache() },
)

/**
 * Encodes [WeatherCache] as JSON. Unknown fields are ignored, so older builds can read newer
 * files; fields added later get defaults, so newer builds can read older files.
 */
internal object WeatherCacheSerializer : Serializer<WeatherCache> {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override val defaultValue: WeatherCache = WeatherCache()

    override suspend fun readFrom(input: InputStream): WeatherCache = try {
        json.decodeFromString(WeatherCache.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable weather cache", e)
    }

    override suspend fun writeTo(t: WeatherCache, output: OutputStream) {
        output.write(json.encodeToString(WeatherCache.serializer(), t).encodeToByteArray())
    }
}
