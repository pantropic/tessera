// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray

/**
 * Stores a list as one JSON array in a text setting, decoded tolerantly per entry like the tile layout:
 * an entry that can't be read is dropped, never the others.
 */
internal object StoredList {

    private val json = Json { ignoreUnknownKeys = true }

    /** [entries] as a JSON array. */
    fun <T> encode(entries: List<T>, serializer: KSerializer<T>): String =
        json.encodeToString(ListSerializer(serializer), entries)

    /** The readable entries stored in [encoded]; empty if it is null or not a JSON array. */
    fun <T : Any> decode(encoded: String?, serializer: KSerializer<T>): List<T> {
        if (encoded.isNullOrBlank()) return emptyList()
        val array = orNull { json.parseToJsonElement(encoded) as? JsonArray }
        return array.orEmpty().mapNotNull { orNull { json.decodeFromJsonElement(serializer, it) } }
    }

    /** What [read] returns, or null if the text isn't what it expects (a `SerializationException` is one of these too). */
    private inline fun <T> orNull(read: () -> T?): T? = try {
        read()
    } catch (_: IllegalArgumentException) {
        null
    }
}
