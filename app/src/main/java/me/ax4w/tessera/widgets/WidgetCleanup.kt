// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.widgets

import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.WidgetProvider

/**
 * The outcome of [cleanUpWidgets].
 *
 * @property tiles the layout with the slots of vanished providers turned back into empty slots.
 * @property idsToDelete widget ids the host should free.
 */
data class WidgetCleanup(val tiles: List<Tile>, val idsToDelete: List<Int>)

/** This slot without its widget; the slot keeps its identity. */
fun TileKind.Widget.emptied(): TileKind.Widget = TileKind.Widget(slotId = slotId)

/**
 * Decides what to free and what to repair so nothing leaks and no slot shows a dead widget.
 *
 * - A filled slot whose provider is gone (its app was uninstalled) becomes an empty slot rather
 *   than vanishing, and its id is freed. A slot without a recorded provider is left alone, since
 *   there is nothing to judge it by.
 * - Every id the host holds that no slot references afterwards is freed (ids that were allocated
 *   and never saved, e.g. after a crash while binding).
 *
 * @param hostIds the ids the widget host currently holds.
 * @param keepIds ids to leave alone even if unreferenced, such as one that is being bound right now.
 * @param isProviderAvailable whether a provider is still installed.
 */
fun cleanUpWidgets(
    tiles: List<Tile>,
    hostIds: Collection<Int>,
    keepIds: Set<Int> = emptySet(),
    isProviderAvailable: (WidgetProvider) -> Boolean,
): WidgetCleanup {
    val repaired = tiles.map { tile ->
        val kind = tile.kind
        if (kind is TileKind.Widget && !kind.isEmpty && kind.provider?.let(isProviderAvailable) == false) {
            tile.copy(kind = kind.emptied())
        } else {
            tile
        }
    }
    val referenced = repaired.mapNotNullTo(mutableSetOf()) { (it.kind as? TileKind.Widget)?.appWidgetId }
    val dropped = tiles.zip(repaired)
        .filter { (before, after) -> before !== after }
        .mapNotNull { (before, _) -> (before.kind as TileKind.Widget).appWidgetId }
    val idsToDelete = (hostIds + dropped).distinct().filter { it !in referenced && it !in keepIds }
    return WidgetCleanup(repaired, idsToDelete)
}
