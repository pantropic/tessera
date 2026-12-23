// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import androidx.datastore.core.CorruptionException
import java.io.ByteArrayInputStream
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
            gridVersion = LEGACY_GRID_VERSION,
        )
        assertEquals(expected, layout)
        assertEquals(listOf(null, null), layout.tiles.map { it.shape })
        assertEquals(packTiles(layout.tiles), placeStartTiles(layout.tiles))
    }

    @Test
    fun layoutWrittenBeforePhotoSlideshowStillLoadsAsAutomatic() = runTest {
        val layout = decode(
            """{"tiles":[{"id":"a","kind":{"type":"weather"},"size":"Wide","shape":"sunny"}],"seeded":true}""",
        )
        assertNull(layout.tiles.single().photoSlideshow)
    }

    @Test
    fun layoutWrittenBeforeClockFacesStillLoadsAsAutomatic() = runTest {
        val layout = decode(
            """{"tiles":[{"id":"a","kind":{"type":"app","app":{"packageName":"p","className":"C","userSerial":0}}},
            {"id":"f","kind":{"type":"folder","folderId":"f","name":"F","apps":[{"app":{"packageName":"q","className":"C","userSerial":0}}]}}],
            "seeded":true}""",
        )
        assertNull(layout.tiles.first().clockFace)
        assertNull((layout.tiles.last().kind as TileKind.Folder).apps.single().clockFace)
    }

    @Test
    fun layoutWrittenBeforeTileShortcutsShowsAllShortcuts() = runTest {
        val layout = decode(
            """{"tiles":[{"id":"a","kind":{"type":"weather"},"size":"Large","shape":"sunny"}],"seeded":true}""",
        )
        assertTrue(layout.tiles.single().showShortcuts)
        assertTrue(layout.tiles.single().hiddenShortcuts.isEmpty())
    }

    @Test
    fun tileShortcutChoicesSurviveARoundTrip() = runTest {
        val layout = TileLayout(
            tiles = listOf(
                tile("off").copy(showShortcuts = false),
                tile("some").copy(hiddenShortcuts = setOf("compose", "contact-1")),
                tile("all"),
            ),
            seeded = true,
        )
        val output = ByteArrayOutputStream()
        TileLayoutSerializer.writeTo(layout, output)
        assertEquals(layout, decode(output.toByteArray().decodeToString()))
    }

    @Test
    fun photoSlideshowAndClockChoicesSurviveARoundTrip() = runTest {
        val layout = TileLayout(
            tiles = listOf(
                tile("on").copy(photoSlideshow = true, clockFace = true),
                tile("off").copy(photoSlideshow = false, clockFace = false),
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
            gridVersion = LEGACY_GRID_VERSION,
        )
        assertEquals(expected, layout)
    }

    @Test
    fun emptyAndFilledWidgetSlotsSurviveARoundTrip() = runTest {
        val provider = WidgetProvider("com.example.clock", "com.example.clock.Widget", userSerial = 10)
        val layout = TileLayout(
            tiles = listOf(
                Tile("empty", TileKind.Widget("empty"), TileSize.Medium),
                Tile("filled", TileKind.Widget("filled", appWidgetId = 42, provider = provider), TileSize.FullWidth),
                Tile("tall", TileKind.Widget("tall", 43, provider), TileSize.FullWidthTall),
            ),
            seeded = true,
        )
        val output = ByteArrayOutputStream()
        TileLayoutSerializer.writeTo(layout, output)
        val decoded = decode(output.toByteArray().decodeToString())
        assertEquals(layout, decoded)
        assertTrue((decoded.tiles[0].kind as TileKind.Widget).isEmpty)
        assertEquals(false, (decoded.tiles[1].kind as TileKind.Widget).isEmpty)
    }

    @Test
    fun widgetSlotWrittenWithOnlyItsIdLoadsAsEmpty() = runTest {
        val layout = decode("""{"tiles":[{"id":"w","kind":{"type":"widget","slotId":"w"},"size":"Medium"}],"seeded":true}""")
        assertEquals(Tile("w", TileKind.Widget("w"), TileSize.Medium), layout.tiles.single())
    }

    @Test
    fun widgetSlotsKeepTheirPlaceBetweenOtherTiles() = runTest {
        val layout = decode(
            """
            {"tiles":[
              {"id":"weather","kind":{"type":"weather"}},
              {"id":"w","kind":{"type":"widget","slotId":"w","appWidgetId":7,
                "provider":{"packageName":"p","className":"p.W","userSerial":0}},"size":"FullWidth"},
              {"id":"weather2","kind":{"type":"weather"}}
            ],"seeded":true}
            """.trimIndent(),
        )
        assertEquals(listOf("weather", "w", "weather2"), layout.tiles.map { it.id })
        assertEquals(TileSize.FullWidth, layout.tiles[1].size)
    }

    @Test
    fun malformedWidgetSlotIsSkippedAndOthersStay() = runTest {
        val layout = decode(
            """
            {"tiles":[
              {"id":"bad","kind":{"type":"widget","appWidgetId":"seven"}},
              {"id":"noslot","kind":{"type":"widget"}},
              {"id":"weather","kind":{"type":"weather"}}
            ],"seeded":true}
            """.trimIndent(),
        )
        assertEquals(listOf("weather"), layout.tiles.map { it.id })
    }

    @Test
    fun unknownSizeFromANewerBuildFallsBackToMedium() = runTest {
        val layout = decode("""{"tiles":[{"id":"a","kind":{"type":"weather"},"size":"Gigantic"}],"seeded":true}""")
        assertEquals(TileSize.Medium, layout.tiles.single().size)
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
        assertEquals(TileLayout(gridVersion = LEGACY_GRID_VERSION), decode("{}"))
    }

    @Test
    fun garbageIsReportedAsCorruption() = runTest {
        assertThrows(CorruptionException::class.java) { runBlocking { decode("not json at all") } }
        assertThrows(CorruptionException::class.java) { runBlocking { decode("[1,2]") } }
    }

    @Test
    fun folderSurvivesARoundTrip() = runTest {
        val layout = TileLayout(
            tiles = listOf(
                Tile(
                    "f",
                    TileKind.Folder(
                        "f",
                        "Games",
                        listOf(FolderApp(TileKind.App(appKey("a")), TileSize.Small, true), FolderApp(shortcut("b"))),
                    ),
                    TileSize.Large,
                ),
            ),
            seeded = true,
        )
        val out = ByteArrayOutputStream()
        TileLayoutSerializer.writeTo(layout, out)
        assertEquals(layout, decode(out.toString(Charsets.UTF_8)))
    }

    /** The stored form: apps and shortcuts each have a field of their own; a child with neither is malformed. */
    @Test
    fun folderChildrenAreReadFromTheirAppOrShortcutField() = runTest {
        val layout = decode(
            """
            {"tiles":[
              {"id":"f","kind":{"type":"folder","folderId":"f","name":"F","apps":[
                {"app":{"packageName":"com.example.a","className":"com.example.a.Main","userSerial":0},"shortcut":null},
                {"app":null,"size":"Small","shortcut":{"shortcut":
                  {"packageName":"com.example.browser","shortcutId":"site","userSerial":0},"label":"Site"}}]}},
              {"id":"bad","kind":{"type":"folder","folderId":"bad","name":"Bad","apps":[{"size":"Small"}]}}
            ],"seeded":true}
            """.trimIndent(),
        )
        val children = (layout.tiles.single().kind as TileKind.Folder).apps
        assertEquals(listOf(FolderApp(appKey("a")), FolderApp(shortcut("site", "Site"), TileSize.Small)), children)
    }

    @Test
    fun folderWithUnknownFieldsAndFutureChildSettingsStillDecodes() = runTest {
        val layout = decode(
            """
            {"tiles":[
              {"id":"f","kind":{"type":"folder","folderId":"f","name":"Mixed","futureField":1,"apps":[
                {"app":{"packageName":"com.example.a","className":"com.example.a.Main","userSerial":0},
                 "size":"Hugest","accent":"red"}]},"size":"Medium"}
            ],"seeded":true}
            """.trimIndent(),
        )
        val folder = layout.tiles.single().kind as TileKind.Folder
        assertEquals("Mixed", folder.name)
        assertEquals(listOf(appKey("a")), folder.apps.map { it.app })
        assertEquals(TileSize.Medium, folder.apps.single().size)
    }

    @Test
    fun folderWithoutAppsFieldDecodesAsEmptyAndAnUnknownKindIsStillSkipped() = runTest {
        val layout = decode(
            """
            {"tiles":[
              {"id":"f","kind":{"type":"folder","folderId":"f","name":"Bare"},"size":"Medium"},
              {"id":"g","kind":{"type":"stack","tiles":[]},"size":"Medium"},
              {"id":"h","kind":{"type":"weather"},"size":"Wide"}
            ],"seeded":true}
            """.trimIndent(),
        )
        assertEquals(listOf("f", "h"), layout.tiles.map { it.id })
        assertTrue((layout.tiles.first().kind as TileKind.Folder).apps.isEmpty())
    }

    @Test
    fun folderChildOriginSurvivesARoundTripAndOldChildrenHaveNone() = runTest {
        val origin = GridOrigin(3, TileSize.Large, TileShape.Circle)
        val layout = TileLayout(
            tiles = listOf(
                Tile("f", TileKind.Folder("f", "F", listOf(FolderApp(TileKind.App(appKey("a")), origin = origin), FolderApp(appKey("b"))))),
            ),
        )
        val bytes = ByteArrayOutputStream().also { runBlocking { TileLayoutSerializer.writeTo(layout, it) } }.toByteArray()
        assertEquals(layout, decode(bytes.decodeToString()))
        val old = decode(
            """{"tiles":[{"id":"f","kind":{"type":"folder","folderId":"f","name":"Old","apps":[
              {"app":{"packageName":"p","className":"c","userSerial":0},"size":"Small"}]}}]}""",
        )
        assertNull((old.tiles.single().kind as TileKind.Folder).apps.single().origin)
    }
}
