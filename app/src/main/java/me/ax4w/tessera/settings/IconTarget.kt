// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.applist.searchRanked
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.LaunchKey
import me.ax4w.tessera.apps.ShortcutKey

/**
 * One row of the "App icons" page: an app or pinned shortcut the user can pick an icon for.
 *
 * @property key what the icon is for.
 * @property label its shown name.
 * @property searchAlias another name the search finds it by: a renamed app's own name.
 */
data class IconTarget(val key: LaunchKey, val label: String, val searchAlias: String? = null) {

    /** Identifies the row as text, which the list and the saved state need. No package is called "shortcut", so none clash. */
    val id: String
        get() = when (key) {
            is AppKey -> "${key.packageName}/${key.className}/${key.userSerial}"
            is ShortcutKey -> "shortcut/${key.packageName}/${key.shortcutId}/${key.userSerial}"
        }

    companion object {
        /** The [apps] and the [shortcuts], given with their names, in one list in the [order] of the names. */
        fun listOf(apps: List<IconTarget>, shortcuts: Map<ShortcutKey, String>, order: Comparator<in String>): List<IconTarget> =
            (apps + shortcuts.map { IconTarget(it.key, it.value) })
                .sortedWith { a, b -> order.compare(a.label, b.label) }

        /** The [targets] the user's [query] finds, best match first as in the app list; all of them for a blank one. */
        fun search(targets: List<IconTarget>, query: String): List<IconTarget> =
            if (query.isBlank()) targets else searchRanked(targets, query, alias = { it.searchAlias }) { it.label }
    }
}
