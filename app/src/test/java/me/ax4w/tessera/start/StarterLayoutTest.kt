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
        TileKind.Weather to TileSize.Medium,
    )

    private val gallery = appKey("gallery")

    @Test
    fun withoutDefaultAppsOnlySpecialTilesRemain() {
        assertEquals(specialTiles, starterTiles(null, listOf(null, null)))
    }

    @Test
    fun theGalleryIsAWideTileRightAfterTheSpecialTiles() {
        assertEquals(
            specialTiles + (TileKind.App(gallery) to TileSize.Wide),
            starterTiles(gallery, emptyList()),
        )
    }

    @Test
    fun defaultAppsFollowTheGalleryInOrderAsMediumTiles() {
        val dialer = appKey("dialer")
        val camera = appKey("camera")
        assertEquals(
            specialTiles + listOf(
                TileKind.App(gallery) to TileSize.Wide,
                TileKind.App(dialer) to TileSize.Medium,
                TileKind.App(camera) to TileSize.Medium,
            ),
            starterTiles(gallery, listOf(dialer, null, camera)),
        )
    }

    @Test
    fun anAppHandlingSeveralDefaultsGetsOneTile() {
        val google = appKey("google")
        assertEquals(
            specialTiles + listOf(TileKind.App(google) to TileSize.Medium),
            starterTiles(null, listOf(google, google)),
        )
    }

    @Test
    fun theGalleryAppKeepsOnlyItsWideTile() {
        assertEquals(
            specialTiles + listOf(TileKind.App(gallery) to TileSize.Wide),
            starterTiles(gallery, listOf(gallery)),
        )
    }
}
