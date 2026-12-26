// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the fuzzy settings search ([searchSettings]) and what its results open. */
class SettingsSearchTest {

    private val settings = listOf(
        SearchableText("Theme", "dark mode, night"),
        SearchableText("Dim wallpaper", "darken"),
        SearchableText("Blur wallpaper", summary = "Soften the wallpaper behind your tiles"),
        SearchableText("Notification badge position", "count"),
        SearchableText("App list"),
        SearchableText("Tiles per row", "density, columns"),
        SearchableText("Tile color", "accent"),
    )

    /** The titles found for [query], best first. */
    private fun find(query: String) = searchSettings(settings, query) { it }.map { it.title }

    @Test
    fun nothingTypedFindsNothing() {
        assertEquals(emptyList<String>(), find(""))
        assertEquals(emptyList<String>(), find("  - "))
    }

    @Test
    fun wordsMatchInAnyOrderAndCase() {
        assertEquals(listOf("Dim wallpaper"), find("WALL dim"))
        assertEquals(listOf("Tile color"), find("color tile"))
        assertEquals(listOf("App list"), find("applist"))
    }

    @Test
    fun typosAndLeftOutLettersStillMatch() {
        assertEquals(listOf("Dim wallpaper", "Blur wallpaper"), find("walpaper"))
        assertEquals(listOf("Notification badge position"), find("bagde"))
        assertEquals(listOf("Notification badge position"), find("notifcations"))
        assertEquals(listOf("Dim wallpaper", "Blur wallpaper"), find("wllppr"))
    }

    @Test
    fun otherWordsForASettingFindIt() {
        assertEquals("Theme", find("dark mode").first())
        assertEquals(listOf("Tiles per row"), find("density"))
    }

    /** The better the match, the higher it is: a title before keywords, keywords before the explanation. */
    @Test
    fun betterMatchesComeFirst() {
        assertEquals(listOf("Tile color", "Tiles per row", "Blur wallpaper"), find("tile"))
        assertEquals(listOf("Dim wallpaper", "Theme").toSet(), find("dark").toSet())
    }

    /** Short words match loosely with nearly everything, so they have to be right. */
    @Test
    fun shortOrUnrelatedWordsDoNotMatchLoosely() {
        assertEquals(emptyList<String>(), find("xyz"))
        assertEquals(emptyList<String>(), find("tix"))
        assertEquals(emptyList<String>(), find("bluetooth"))
        assertEquals(emptyList<String>(), find("wallpaper zebra"))
    }

    /** Every topic can be found, and a setting is listed once per page, as its row is found by its title. */
    @Test
    fun theIndexIsCompleteAndUnambiguous() {
        assertTrue(SettingsPage.topics.all { topic -> SETTINGS_INDEX.any { it.page == topic } })
        val rows = SETTINGS_INDEX.map { SettingsRow(it.page, it.title) }
        assertEquals(rows.distinct(), rows)
        assertTrue(SETTINGS_INDEX.none { it.page == SettingsPage.Main })
    }

    /** A setting that doesn't show yet leads to the one that has to be set first. */
    @Test
    fun aHiddenSettingLeadsToWhatShowsIt() {
        val beside = SETTINGS_INDEX.single {
            it.dependsOn.any { needed -> needed.row.page == SettingsPage.Tiles } &&
                it.page == SettingsPage.StartButtons
        }
        assertEquals(SettingsPage.Tiles, beside.target(LauncherSettings()).page)
        assertEquals(SettingsPage.StartButtons, beside.target(LauncherSettings(tilesPerRow = TilesPerRow.Two)).page)
        // Whatever has to be set first always shows itself, or this would lead nowhere.
        for (needed in SETTINGS_INDEX.flatMap { it.dependsOn }) {
            assertTrue(
                SETTINGS_INDEX.any {
                    it.page == needed.row.page && it.title == needed.row.title
                } || needed.row.page == SettingsPage.Motion,
            )
        }
    }
}
