// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.decodeFromJsonElement

/** Longest name the user can give an app; like a folder name, it has to fit on a small tile's label. */
const val APP_NAME_MAX_LENGTH = 30

/**
 * Pure rules for the names users give apps ("Material Notes" shown as "Notes").
 *
 * One name per [AppKey], so it follows the app everywhere (app list, tiles, folders) and a work-profile
 * copy is named separately. Names are stored as one JSON array of `{app, name}` entries, decoded
 * tolerantly per entry like the tile layout: an unreadable entry is dropped, never the others. Names of
 * apps that are no longer installed stay stored and come back with the app, like hidden apps.
 */
object AppNames {

    private val json = Json { ignoreUnknownKeys = true }

    /** One stored entry. Field names are persisted; never rename them. */
    @Serializable
    private data class StoredName(val app: AppKey, val name: String)

    /** [names] as a JSON array, ordered by app so the stored text does not change without a reason. */
    fun encode(names: Map<AppKey, String>): String = json.encodeToString(
        names.entries
            .sortedWith(compareBy({ it.key.packageName }, { it.key.className }, { it.key.userSerial }))
            .map { StoredName(it.key, it.value) },
    )

    /** The names stored in [encoded]; empty if it is null or not a JSON array. Blank names are dropped. */
    fun decode(encoded: String?): Map<AppKey, String> {
        if (encoded.isNullOrBlank()) return emptyMap()
        val array = try {
            json.parseToJsonElement(encoded) as? JsonArray
        } catch (_: SerializationException) {
            null
        }
        return array.orEmpty()
            .mapNotNull(::decodeEntryOrNull)
            .mapNotNull { stored -> sanitize(stored.name)?.let { stored.app to it } }
            .toMap()
    }

    /** The name to store for the user's [raw] input: trimmed and cut to [APP_NAME_MAX_LENGTH]; null if blank. */
    fun sanitize(raw: String): String? = raw.trim().take(APP_NAME_MAX_LENGTH).trim().ifEmpty { null }

    /**
     * [names] after the user named [key] [raw]. A blank name, or the app's own name [original], removes
     * the entry, so the app goes back to following its own (translated, updated) name.
     */
    fun withName(names: Map<AppKey, String>, key: AppKey, raw: String, original: String): Map<AppKey, String> {
        val name = sanitize(raw)
        return if (name == null || name == original) names - key else names + (key to name)
    }

    /** What [key] is called: the user's name for it, else its [original] name. */
    fun labelOf(key: AppKey, original: String, names: Map<AppKey, String>): String = names[key] ?: original

    /** One stored entry, or null if it cannot be read. */
    private fun decodeEntryOrNull(element: JsonElement): StoredName? = try {
        json.decodeFromJsonElement<StoredName>(element)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}
