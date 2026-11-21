// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.appKey
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for [starterTiles]. */
class StarterLayoutTest {

    private val specialTiles = listOf(
        TileKind.Clock to TileSize.Wide,
        TileKind.Photos to TileSize.Medium,
        TileKind.Music to TileSize.Medium,
        TileKind.Weather to TileSize.Medium,
    )

    @Test
    fun withoutDefaultAppsOnlySpecialTilesRemain() {
        assertEquals(specialTiles, starterTiles(listOf(null, null)))
    }

    @Test
    fun defaultAppsFollowInOrderAsMediumTiles() {
        val dialer = appKey("dialer")
        val camera = appKey("camera")
        assertEquals(
            specialTiles + listOf(TileKind.App(dialer) to TileSize.Medium, TileKind.App(camera) to TileSize.Medium),
            starterTiles(listOf(dialer, null, camera)),
        )
    }

    @Test
    fun anAppHandlingSeveralDefaultsGetsOneTile() {
        val google = appKey("google")
        assertEquals(specialTiles + listOf(TileKind.App(google) to TileSize.Medium), starterTiles(listOf(google, google)))
    }
}
