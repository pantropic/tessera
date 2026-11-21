// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
              {"id":"clock","kind":{"type":"clock"},"size":"Wide"},
              {"id":"app","kind":{"type":"app","app":{"packageName":"com.example.app",
                "className":"com.example.app.Main","userSerial":0}},"size":"Medium"}
            ],"seeded":true}
            """.trimIndent(),
        )
        val expected = TileLayout(
            tiles = listOf(
                Tile("clock", TileKind.Clock, TileSize.Wide),
                Tile("app", TileKind.App(appKey("app")), TileSize.Medium),
            ),
            seeded = true,
        )
        assertEquals(expected, layout)
        assertEquals(listOf(null, null), layout.tiles.map { it.shape })
    }

    @Test
    fun shapesSurviveARoundTrip() = runTest {
        val layout = TileLayout(
            tiles = listOf(Tile("a", TileKind.Music, TileSize.Large, TileShape.Clover8Leaf)),
            seeded = true,
        )
        val output = ByteArrayOutputStream()
        TileLayoutSerializer.writeTo(layout, output)
        assertEquals(layout, decode(output.toByteArray().decodeToString()))
    }

    @Test
    fun unknownShapeFromANewerBuildFallsBackToTheDefault() = runTest {
        val layout = decode("""{"tiles":[{"id":"a","kind":{"type":"photos"},"shape":"hexagon"}],"seeded":true}""")
        val tile = layout.tiles.single()
        assertNull(tile.shape)
        assertEquals(TileShape.Clover4Leaf, effectiveShape(tile))
    }
}
