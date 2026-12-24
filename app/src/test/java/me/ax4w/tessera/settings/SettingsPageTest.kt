// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests the settings page tree: where back leads and which page a link opens. */
class SettingsPageTest {

    /** The main list is the root; back from it leaves settings. */
    @Test
    fun mainIsTheRoot() {
        assertNull(SettingsPage.Main.parent)
        assertEquals(0, SettingsPage.Main.depth)
    }

    /** Every topic hangs directly off the main list, and every page is a topic or below one. */
    @Test
    fun topicsHangOffTheMainList() {
        for (topic in SettingsPage.topics) {
            assertEquals(SettingsPage.Main, topic.parent)
            assertEquals(1, topic.depth)
        }
        for (page in SettingsPage.entries - SettingsPage.Main) {
            assertTrue("$page is not reachable from a topic", generateSequence(page) { it.parent }.any { it in SettingsPage.topics })
        }
    }

    /** Backup and Experimental are topics of their own, listed in that order right before About. */
    @Test
    fun backupAndExperimentalComeBeforeAbout() {
        assertEquals(SettingsPage.Main, SettingsPage.Backup.parent)
        assertEquals(SettingsPage.Main, SettingsPage.Experimental.parent)
        val about = SettingsPage.topics.indexOf(SettingsPage.About)
        assertEquals(about - 1, SettingsPage.topics.indexOf(SettingsPage.Experimental))
        assertEquals(about - 2, SettingsPage.topics.indexOf(SettingsPage.Backup))
    }

    /** The look comes first, by what users think of: colors, the start screen, icons, then motion. */
    @Test
    fun lookTopicsComeFirst() {
        assertEquals(
            listOf(SettingsPage.Colors, SettingsPage.StartScreen, SettingsPage.Icons, SettingsPage.Motion),
            SettingsPage.topics.take(4),
        )
    }

    /** A picker returns to the topic it was opened from. */
    @Test
    fun pickersReturnToTheirTopic() {
        assertEquals(SettingsPage.Icons, SettingsPage.IconPacks.parent)
        assertEquals(SettingsPage.IconPacks, SettingsPage.AppIcons.parent)
        assertEquals(SettingsPage.LiveTiles, SettingsPage.PhotoFolders.parent)
        assertEquals(SettingsPage.Weather, SettingsPage.CitySearch.parent)
        assertEquals(SettingsPage.About, SettingsPage.Libraries.parent)
        assertEquals(SettingsPage.About, SettingsPage.Changelog.parent)
        assertEquals(SettingsPage.AppList, SettingsPage.HiddenApps.parent)
        assertEquals(SettingsPage.Colors, SettingsPage.ColorThemes.parent)
        assertEquals(SettingsPage.ColorThemes, SettingsPage.ColorThemeEditor.parent)
        assertEquals(3, SettingsPage.ColorThemeEditor.depth)
        assertEquals(2, SettingsPage.CitySearch.depth)
    }

    /** Opened from a link, back from the linked page leaves settings; deeper pages still go back to it. */
    @Test
    fun backFromTheLinkedPageLeavesSettings() {
        assertNull(SettingsPage.backFrom(SettingsPage.Weather, entry = SettingsPage.Weather))
        assertEquals(SettingsPage.Weather, SettingsPage.backFrom(SettingsPage.CitySearch, entry = SettingsPage.Weather))
        // Opened normally, back from a topic shows the main list, and back from that leaves.
        assertEquals(SettingsPage.Main, SettingsPage.backFrom(SettingsPage.Weather, entry = SettingsPage.Main))
        assertNull(SettingsPage.backFrom(SettingsPage.Main, entry = SettingsPage.Main))
    }

    /** A link from elsewhere opens the target's topic page; no target opens the main list. */
    @Test
    fun targetsOpenTheirTopic() {
        assertEquals(SettingsPage.Weather, SettingsPage.forTarget(SettingsTarget.Weather))
        assertEquals(SettingsPage.LiveTiles, SettingsPage.forTarget(SettingsTarget.LiveTiles))
        assertEquals(SettingsPage.Main, SettingsPage.forTarget(null))
    }
}
