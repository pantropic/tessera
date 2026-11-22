// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import java.io.ByteArrayInputStream
import androidx.datastore.core.CorruptionException
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [TileLayoutSerializer], especially compatibility with files from other versions. */
class TileLayoutSerializerTest {

    /** Decodes [json] the way DataStore reads the layout file. */
    private suspend fun decode(json: String): TileLayout =
        TileLayoutSerializer.readFrom(ByteArrayInputStream(json.encodeToByteArray()))

    @Test
    fun layoutWrittenBeforeTileShapesStillLoads() = runTest {
        // A file as written by builds without tile shapes.
        val layout = decode(
            """
            {"tiles":[
              {"id":"weather","kind":{"type":"weather"},"size":"Wide"},
              {"id":"app","kind":{"type":"app","app":{"packageName":"com.example.app",
                "className":"com.example.app.Main","userSerial":0}},"size":"Medium"}
            ],"seeded":true}
            """.trimIndent(),
        )
        val expected = TileLayout(
            tiles = listOf(
                Tile("weather", TileKind.Weather, TileSize.Wide),
                Tile("app", TileKind.App(appKey("app")), TileSize.Medium),
            ),
            seeded = true,
        )
        assertEquals(expected, layout)
        assertEquals(listOf(null, null), layout.tiles.map { it.shape })
    }

    @Test
    fun layoutWrittenBeforePhotoSlideshowStillLoadsAsAutomatic() = runTest {
        val layout = decode(
            """{"tiles":[{"id":"a","kind":{"type":"weather"},"size":"Wide","shape":"sunny"}],"seeded":true}""",
        )
        assertNull(layout.tiles.single().photoSlideshow)
    }

    @Test
    fun photoSlideshowChoiceSurvivesARoundTrip() = runTest {
        val layout = TileLayout(
            tiles = listOf(
                tile("on").copy(photoSlideshow = true),
                tile("off").copy(photoSlideshow = false),
                tile("auto"),
            ),
            seeded = true,
        )
        val output = ByteArrayOutputStream()
        TileLayoutSerializer.writeTo(layout, output)
        assertEquals(layout, decode(output.toByteArray().decodeToString()))
    }

    @Test
    fun shapesSurviveARoundTrip() = runTest {
        val layout = TileLayout(
            tiles = listOf(Tile("a", TileKind.Weather, TileSize.Large, TileShape.Clover8Leaf)),
            seeded = true,
        )
        val output = ByteArrayOutputStream()
        TileLayoutSerializer.writeTo(layout, output)
        assertEquals(layout, decode(output.toByteArray().decodeToString()))
    }

    @Test
    fun unknownShapeFromANewerBuildFallsBackToTheDefault() = runTest {
        val layout = decode("""{"tiles":[{"id":"a","kind":{"type":"weather"},"shape":"hexagon"}],"seeded":true}""")
        val tile = layout.tiles.single()
        assertNull(tile.shape)
        assertEquals(TileShape.Sunny, effectiveShape(tile))
    }

    @Test
    fun removedMusicClockAndPhotosTilesAreDroppedAndOthersStayIntact() = runTest {
        val layout = decode(
            """
            {"tiles":[
              {"id":"clock","kind":{"type":"clock"},"size":"Wide"},
              {"id":"music","kind":{"type":"music"},"size":"Medium","shape":"cookie_9"},
              {"id":"weather","kind":{"type":"weather"},"size":"Medium"},
              {"id":"photos","kind":{"type":"photos"},"size":"Large"},
              {"id":"app","kind":{"type":"app","app":{"packageName":"com.example.app",
                "className":"com.example.app.Main","userSerial":0}},"size":"Medium"}
            ],"seeded":true}
            """.trimIndent(),
        )
        val expected = TileLayout(
            tiles = listOf(
                Tile("weather", TileKind.Weather, TileSize.Medium),
                Tile("app", TileKind.App(appKey("app")), TileSize.Medium),
            ),
            seeded = true,
        )
        assertEquals(expected, layout)
    }

    @Test
    fun malformedTilesAreSkipped() = runTest {
        val layout = decode(
            """{"tiles":[42,{"id":"x"},{"id":"weather","kind":{"type":"weather"}}],"seeded":true}""",
        )
        assertEquals(listOf("weather"), layout.tiles.map { it.id })
        assertTrue(layout.seeded)
    }

    @Test
    fun missingFieldsFallBackToDefaults() = runTest {
        assertEquals(TileLayout(), decode("{}"))
    }

    @Test
    fun garbageIsReportedAsCorruption() = runTest {
        assertThrows(CorruptionException::class.java) { runBlocking { decode("not json at all") } }
        assertThrows(CorruptionException::class.java) { runBlocking { decode("[1,2]") } }
    }
}
