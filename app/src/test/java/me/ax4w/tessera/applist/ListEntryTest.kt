// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import me.ax4w.tessera.tiles.OWN_TILES
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.ownTileInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [ListEntry.OwnTile] and how own tiles take part in search. */
class ListEntryTest {

    private val weather = ListEntry.OwnTile(requireNotNull(TileKind.Weather.ownTileInfo()), "Weather")

    /** An own tile pins its own kind. */
    @Test
    fun ownTilePinsItsKind() {
        assertEquals(TileKind.Weather, weather.tileKind)
    }

    /** Keys are stable across instances and unique per own kind. */
    @Test
    fun ownTileKeysAreStableAndUnique() {
        assertEquals(weather.key, weather.copy().key)
        val keys = OWN_TILES.map { ListEntry.OwnTile(it, "").key }
        assertEquals(keys.size, keys.distinct().size)
        // The key names the kind, not the (translatable) label.
        assertEquals(weather.key, weather.copy(label = "Wetter").key)
    }

    /** The widget entry can be added again and again, so it never counts as pinned. */
    @Test
    fun widgetEntryIsRepeatableAndNeverPinned() {
        val widget = OWN_TILES.single { it.kind is TileKind.Widget }.let { ListEntry.OwnTile(it, "Widget") }
        assertTrue(widget.repeatable)
        assertFalse(weather.repeatable)
        val state = AppListUiState(pinnedKinds = setOf(widget.tileKind, TileKind.Weather))
        assertFalse(state.isPinned(widget))
        assertTrue(state.isPinned(weather))
    }

    /** Own tiles are matched by label with the same rules as apps. */
    @Test
    fun ownTilesAreSearchable() {
        assertEquals(listOf(weather), searchRanked(listOf(weather), "wea") { it.label })
        assertEquals(listOf(weather), searchRanked(listOf(weather), "ATH") { it.label })
        assertEquals(emptyList<ListEntry>(), searchRanked(listOf(weather), "maps") { it.label })
    }
}
