// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import kotlinx.serialization.json.Json

/**
 * Pure rules for apps the user hid from the app list.
 *
 * Hidden apps are stored as a string set of serialized [AppKey]s. The key includes the profile, so
 * a work-profile copy is hidden separately from the personal one. Keys of apps that are no longer
 * installed stay stored but never match an entry, so they are harmless: if the app comes back, it
 * is still hidden.
 */
object HiddenApps {

    private val json = Json { ignoreUnknownKeys = true }

    /** The stored form of [key]; stable, as it is persisted. */
    fun encode(key: AppKey): String = json.encodeToString(AppKey.serializer(), key)

    /** The key stored as [stored], or null if it cannot be read (it is then ignored, never an error). */
    fun decode(stored: String): AppKey? = try {
        json.decodeFromString(AppKey.serializer(), stored)
    } catch (_: IllegalArgumentException) {
        null
    }

    /** The readable keys among the [stored] strings. */
    fun decodeAll(stored: Set<String>): Set<AppKey> = stored.mapNotNullTo(mutableSetOf(), ::decode)

    /**
     * [items] without the hidden ones, in their order; what the app list shows.
     *
     * @param key the app an item stands for. Generic so the rule is testable without Android types.
     */
    fun <T> visible(items: List<T>, hidden: Set<AppKey>, key: (T) -> AppKey): List<T> =
        if (hidden.isEmpty()) items else items.filter { key(it) !in hidden }

    /**
     * The hidden ones among the installed [items], in their order; what the "Hidden apps" page lists.
     *
     * @param key see [visible].
     */
    fun <T> installedHidden(items: List<T>, hidden: Set<AppKey>, key: (T) -> AppKey): List<T> =
        if (hidden.isEmpty()) emptyList() else items.filter { key(it) in hidden }
}
