// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlin.random.Random
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import me.ax4w.tessera.tiles.TileSize.Large
import me.ax4w.tessera.tiles.TileSize.Medium
import me.ax4w.tessera.tiles.TileSize.Small
import me.ax4w.tessera.tiles.TileSize.Wide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the tile shape rules: [defaultShape], [allowedShapes], [randomShape] and [effectiveShape]. */
class TileShapeTest {

    private val squareSizes = listOf(Small, Medium, Large)
    private val app = TileKind.App(appKey("app"))
    private val liveKinds = listOf(TileKind.Weather)

    @Test
    fun appTilesDefaultToRoundedSquaresAtEverySize() {
        for (size in TileSize.entries) assertEquals(TileShape.Squircle, defaultShape(app, size))
    }

    @Test
    fun liveTilesHaveFittingSquareDefaults() {
        val expected = mapOf(
            TileKind.Weather to TileShape.Sunny,
        )
        for ((kind, shape) in expected) {
            for (size in squareSizes) assertEquals("$kind at $size", shape, defaultShape(kind, size))
        }
    }

    @Test
    fun randomShapesFitTheSizeAndVary() {
        val random = Random(42)
        for (size in TileSize.entries) {
            val picked = List(200) { randomShape(size, random) }.toSet()
            assertTrue("$size: $picked", allowedShapes(size).containsAll(picked))
            assertEquals("$size uses every allowed shape", allowedShapes(size).toSet(), picked)
        }
    }

    @Test
    fun liveTilesBecomePillsWhenWide() {
        for (kind in liveKinds) assertEquals(TileShape.Pill, defaultShape(kind, Wide))
    }

    @Test
    fun everyDefaultIsAllowedForItsSize() {
        for (kind in liveKinds + app) {
            for (size in TileSize.entries) {
                assertTrue("$kind at $size", defaultShape(kind, size) in allowedShapes(size))
            }
        }
    }

    @Test
    fun wideTilesAllowOnlyAspectAwareShapes() {
        val expected = listOf(TileShape.Squircle, TileShape.Slanted, TileShape.Pill, TileShape.ClamShell, TileShape.Bun)
        for (size in TileSize.entries.filterNot { it.isSquare }) assertEquals(expected, allowedShapes(size))
    }

    @Test
    fun bunIsLastInEveryPickerAndSurvivesResizing() {
        val tile = Tile("t", app, Small, TileShape.Bun)
        for (size in TileSize.entries) {
            assertEquals(size.name, TileShape.Bun, allowedShapes(size).last())
            assertEquals(size.name, TileShape.Bun, effectiveShape(tile.copy(size = size)))
        }
    }

    @Test
    fun slantedSurvivesResizingBetweenSquareAndWideTiles() {
        val tile = Tile("t", app, Small, TileShape.Slanted)
        for (size in TileSize.entries) assertEquals(TileShape.Slanted, effectiveShape(tile.copy(size = size)))
    }

    @Test
    fun squareTilesExcludeWideOnlyShapes() {
        val expected = TileShape.entries - setOf(TileShape.Pill, TileShape.ClamShell)
        for (size in squareSizes) assertEquals(expected, allowedShapes(size))
    }

    @Test
    fun clamShellReturnsAfterResizingThroughASquareSize() {
        val tile = Tile("t", app, Wide, TileShape.ClamShell)
        val square = tile.copy(size = Medium)
        assertEquals(TileShape.Squircle, effectiveShape(square))
        assertEquals(TileShape.ClamShell, effectiveShape(square.copy(size = Wide)))
    }

    @Test
    fun onlyWideIsNotSquare() {
        assertFalse(Wide.isSquare)
        for (size in squareSizes) assertTrue(size.isSquare)
    }

    @Test
    fun storedShapeWinsWhenAllowed() {
        assertEquals(TileShape.Gem, effectiveShape(Tile("t", app, Medium, TileShape.Gem)))
        assertEquals(TileShape.Pill, effectiveShape(Tile("t", app, Wide, TileShape.Pill)))
    }

    @Test
    fun withoutStoredShapeTheDefaultIsUsed() {
        assertEquals(TileShape.Sunny, effectiveShape(Tile("t", TileKind.Weather, Small)))
    }

    @Test
    fun resizingToWideFallsBackAndResizingBackRestoresTheShape() {
        val flower = Tile("t", app, Medium, TileShape.Flower)
        val wide = listOf(flower).withTileUpdated("t") { it.copy(size = Wide) }.single()
        assertEquals(TileShape.Flower, wide.shape)
        assertEquals(TileShape.Squircle, effectiveShape(wide))
        assertEquals(TileShape.Pill, effectiveShape(wide.copy(kind = TileKind.Weather)))
        assertEquals(TileShape.Flower, effectiveShape(wide.copy(size = Large)))
    }

    @Test
    fun aPillFallsBackOnSquareSizes() {
        assertEquals(TileShape.Squircle, effectiveShape(Tile("t", app, Small, TileShape.Pill)))
        assertEquals(TileShape.Sunny, effectiveShape(Tile("t", TileKind.Weather, Large, TileShape.Pill)))
    }

    @Test
    fun withTileUpdatedChangesOnlyTheMatchingTile() {
        val tiles = tiles(Small, Medium)
        val updated = tiles.withTileUpdated("t1") { it.copy(shape = TileShape.Gem) }
        assertEquals(listOf(null, TileShape.Gem), updated.map { it.shape })
        assertEquals(tiles, tiles.withTileUpdated("missing") { it.copy(shape = TileShape.Gem) })
    }

    @Test
    fun serialNamesAreStable() {
        val expected = listOf(
            "squircle", "slanted", "circle", "flower", "clover_4_leaf", "clover_8_leaf", "cookie_4", "cookie_6", "cookie_7",
            "cookie_9", "cookie_12", "sunny", "very_sunny", "puffy", "puffy_diamond", "soft_burst", "gem",
            "pentagon", "arch", "ghostish", "pill", "clam_shell", "bun",
        )
        val encoded = Json.encodeToString(ListSerializer(TileShape.serializer()), TileShape.entries)
        assertEquals(expected.joinToString(",", "[", "]") { "\"$it\"" }, encoded)
    }
}
