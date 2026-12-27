// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import java.io.ByteArrayOutputStream
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import me.ax4w.tessera.apps.ShortcutKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the shortcut tile kind: building it from a pin request, its visibility and its storage. */
@OptIn(ExperimentalCoroutinesApi::class)
class ShortcutTilesTest {

    private val key = ShortcutKey("com.example.browser", "site-1", userSerial = 0)
    private val kind = TileKind.Shortcut(key, "Example site")

    private suspend fun roundTrip(layout: TileLayout): TileLayout {
        val output = ByteArrayOutputStream()
        TileLayoutSerializer.writeTo(layout, output)
        return TileLayoutSerializer.readFrom(output.toByteArray().inputStream())
    }

    @Test
    fun requestBecomesATileLabelledWithTheShortLabel() {
        assertEquals(kind, pinnedShortcutKind(key, " Example site ", "A long name", "Browser"))
    }

    @Test
    fun blankShortLabelFallsBackToLongThenToTheAppName() {
        assertEquals("A long name", pinnedShortcutKind(key, "  ", "A long name", "Browser")?.label)
        assertEquals("Browser", pinnedShortcutKind(key, null, null, "Browser")?.label)
    }

    @Test
    fun requestWithoutAnIdIsRejected() {
        assertNull(pinnedShortcutKind(key.copy(shortcutId = " "), "x", null, "Browser"))
        assertNull(pinnedShortcutKind(key.copy(packageName = ""), "x", null, "Browser"))
    }

    @Test
    fun enabledShortcutIsLaunchableUnderItsCurrentLabel() {
        val found = listOf(ShortcutFacts(key, "New name", enabled = true))
        assertEquals(mapOf(key to "New name"), launchableShortcuts(listOf(kind), found))
    }

    @Test
    fun shortcutWithoutALabelKeepsTheStoredOne() {
        val found = listOf(ShortcutFacts(key, null, enabled = true))
        assertEquals(mapOf(key to "Example site"), launchableShortcuts(listOf(kind), found))
    }

    @Test
    fun missingOrDisabledShortcutIsNotLaunchable() {
        assertTrue(launchableShortcuts(listOf(kind), emptyList()).isEmpty())
        assertTrue(launchableShortcuts(listOf(kind), listOf(ShortcutFacts(key, "x", enabled = false))).isEmpty())
    }

    /** A browser can remove or rename a web app while its tile stays the same; the tile has to notice. */
    @Test
    fun shortcutsAreLookedUpAgainWhenTheirAppChangesThem() = runTest {
        val tiles = MutableStateFlow(listOf(Tile("s", kind, TileSize.Small)))
        val revision = MutableStateFlow(0)
        val lookUps = mutableListOf<Set<TileKind.Shortcut>>()
        backgroundScope.launch { tiles.lookUpShortcuts(revision) { it }.collect(lookUps::add) }
        runCurrent()
        revision.value++
        runCurrent()
        assertEquals(listOf(setOf(kind), setOf(kind)), lookUps)
    }

    @Test
    fun otherTileChangesDoNotLookShortcutsUpAgain() = runTest {
        val tiles = MutableStateFlow(listOf(Tile("s", kind, TileSize.Small)))
        val lookUps = mutableListOf<Set<TileKind.Shortcut>>()
        backgroundScope.launch { tiles.lookUpShortcuts(MutableStateFlow(0)) { it }.collect(lookUps::add) }
        runCurrent()
        tiles.value += tile("a")
        runCurrent()
        assertEquals(listOf(setOf(kind)), lookUps)
    }

    @Test
    fun visibilityFollowsTheLaunchableSetOnceKnown() {
        assertTrue(isShortcutVisible(key, null))
        assertTrue(isShortcutVisible(key, mapOf(key to "x")))
        assertFalse(isShortcutVisible(key, emptyMap()))
    }

    @Test
    fun shortcutTileSurvivesARoundTrip() = runTest {
        val layout = TileLayout(listOf(Tile("s", kind, TileSize.Small), tile("a")), seeded = true)
        assertEquals(layout, roundTrip(layout))
    }

    @Test
    fun shortcutTileIsStoredUnderItsStableName() = runTest {
        val output = ByteArrayOutputStream()
        TileLayoutSerializer.writeTo(TileLayout(listOf(Tile("s", kind))), output)
        assertTrue(output.toString().contains("\"type\":\"shortcut\""))
    }

    @Test
    fun layoutWithAShortcutLoadsNextToKindsThisBuildDoesNotKnow() = runTest {
        val layout = TileLayoutSerializer.readFrom(
            """
            {"tiles":[
              {"id":"future","kind":{"type":"hologram"},"size":"Medium"},
              {"id":"s","kind":{"type":"shortcut","shortcut":{"packageName":"com.example.browser",
                "shortcutId":"site-1","userSerial":0},"label":"Example site","newField":1},"size":"Small"}
            ],"seeded":true}
            """.trimIndent().byteInputStream(),
        )
        assertEquals(listOf(Tile("s", kind, TileSize.Small)), layout.tiles)
    }

    @Test
    fun malformedShortcutTileIsSkippedWithoutResettingTheLayout() = runTest {
        val layout = TileLayoutSerializer.readFrom(
            """{"tiles":[{"id":"bad","kind":{"type":"shortcut"},"size":"Small"},
              {"id":"weather","kind":{"type":"weather"},"size":"Wide"}],"seeded":true}""".byteInputStream(),
        )
        assertEquals(listOf("weather"), layout.tiles.map { it.id })
    }
}
