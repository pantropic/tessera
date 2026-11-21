// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [ownTileInfo] and [OWN_TILES]. */
class OwnTilesTest {

    /** App tiles are not Tessera's own and have no own glyph or name. */
    @Test
    fun appKindHasNoOwnInfo() {
        assertNull(TileKind.App(appKey("maps")).ownTileInfo())
    }

    /** Weather is offered, and every offered kind maps back to the same info. */
    @Test
    fun ownTilesMatchTheirKinds() {
        assertTrue(OWN_TILES.any { it.kind == TileKind.Weather })
        OWN_TILES.forEach { info -> assertEquals(info, info.kind.ownTileInfo()) }
    }

    /** Each kind is offered once, so the list never shows two rows for one tile. */
    @Test
    fun ownTilesAreDistinct() {
        assertEquals(OWN_TILES.size, OWN_TILES.map { it.kind }.distinct().size)
    }
}
