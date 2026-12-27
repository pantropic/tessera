// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import me.ax4w.tessera.apps.ShortcutKey

/**
 * What the platform says about one pinned shortcut; an Android-free copy of the few
 * `ShortcutInfo` fields the launcher cares about, so the decisions below stay pure and testable.
 *
 * @property key which shortcut it is.
 * @property label its short label, or the long one when there is no short label; null if it has neither.
 * @property enabled whether the shortcut can be launched right now (not removed, disabled or
 *   otherwise blocked by its app).
 */
data class ShortcutFacts(val key: ShortcutKey, val label: String?, val enabled: Boolean)

/**
 * The tile a pin request for the shortcut [key] becomes, or null if the request is unusable (no
 * id to find the shortcut by).
 *
 * @param shortLabel the shortcut's short label, if it has one.
 * @param longLabel the shortcut's long label, used when the short one is missing or blank.
 * @param fallbackLabel what to call it when the shortcut has no label at all (its app's name).
 */
fun pinnedShortcutKind(
    key: ShortcutKey,
    shortLabel: CharSequence?,
    longLabel: CharSequence?,
    fallbackLabel: String,
): TileKind.Shortcut? {
    if (key.shortcutId.isBlank() || key.packageName.isBlank()) return null
    val label = listOf(shortLabel, longLabel).firstNotNullOfOrNull { it?.toString()?.trim()?.takeIf(String::isNotEmpty) }
    return TileKind.Shortcut(key, label ?: fallbackLabel)
}

/**
 * The shortcut tiles that can be launched, with the name to show: the current label when the
 * platform knows the shortcut and it is enabled, else the label stored at pin time. A shortcut the
 * platform does not return (removed, its app uninstalled) or reports as disabled is left out, so
 * [visibleTiles][me.ax4w.tessera.start.visibleTiles] hides its tile; the tile stays stored and
 * returns if the shortcut does.
 *
 * @param wanted the shortcut tiles on the start screen.
 * @param found what the platform answered for them.
 */
fun launchableShortcuts(wanted: Collection<TileKind.Shortcut>, found: Collection<ShortcutFacts>): Map<ShortcutKey, String> {
    val byKey = found.associateBy { it.key }
    return wanted.mapNotNull { tile ->
        val facts = byKey[tile.shortcut]?.takeIf { it.enabled } ?: return@mapNotNull null
        tile.shortcut to (facts.label?.takeIf(String::isNotBlank) ?: tile.label)
    }.toMap()
}

/** Every pinned shortcut among these tiles, on the grid and inside folders. */
fun List<Tile>.pinnedShortcuts(): Set<TileKind.Shortcut> = flatMapTo(linkedSetOf()) { tile ->
    when (val kind = tile.kind) {
        is TileKind.Shortcut -> listOf(kind)
        is TileKind.Folder -> kind.apps.mapNotNull { it.shortcut }
        else -> emptyList()
    }
}

/**
 * What [lookUp] answers for the pinned shortcuts among these tiles, asked again when those shortcuts
 * change and on every new [revision], as an app can rename or remove a shortcut while its tile stays the
 * same. Other changes to the tiles ask nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> Flow<List<Tile>>.lookUpShortcuts(revision: Flow<Int>, lookUp: suspend (Set<TileKind.Shortcut>) -> T): Flow<T> =
    combine(map { it.pinnedShortcuts() }.distinctUntilChanged(), revision) { shortcuts, _ -> shortcuts }.mapLatest(lookUp)

/**
 * Whether a tile for [shortcut] is shown. [launchable] is null while it is not known yet (startup,
 * or no way to ask), when every shortcut tile counts as visible so tiles do not flash away.
 */
fun isShortcutVisible(shortcut: ShortcutKey, launchable: Map<ShortcutKey, String>?): Boolean =
    launchable == null || shortcut in launchable
