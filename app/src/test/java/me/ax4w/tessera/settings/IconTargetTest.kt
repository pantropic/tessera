// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.ShortcutKey
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests what the "App icons" page lists. */
class IconTargetTest {

    private val browser = AppKey("com.browser", "Main", 0)
    private val notes = AppKey("com.notes", "Main", 0)
    private val webApp = ShortcutKey("com.browser", "Main", 0)

    /** A web app is found under its own name, like any other app. */
    @Test
    fun `shortcuts are sorted in among the apps`() {
        val apps = listOf(IconTarget(browser, "Browser"), IconTarget(notes, "notes"))
        val targets = IconTarget.listOf(apps, mapOf(webApp to "Mastodon"), String.CASE_INSENSITIVE_ORDER)
        assertEquals(listOf(browser, webApp, notes), targets.map { it.key })
    }

    /** A renamed app is found by both names, as in the app list; a blank search hides nothing. */
    @Test
    fun `search finds shown and own names`() {
        val targets =
            listOf(IconTarget(browser, "Web", searchAlias = "Browser"), IconTarget(notes, "Notes"), IconTarget(webApp, "Mastodon"))
        assertEquals(listOf(browser), IconTarget.search(targets, "brow").map { it.key })
        assertEquals(listOf(webApp), IconTarget.search(targets, "masto").map { it.key })
        assertEquals(targets, IconTarget.search(targets, " "))
    }

    /** Two rows with the same id would crash the list. */
    @Test
    fun `an app and a shortcut never share an id`() {
        val targets = IconTarget.listOf(listOf(IconTarget(browser, "Browser")), mapOf(webApp to "Browser"), String.CASE_INSENSITIVE_ORDER)
        assertEquals(2, targets.distinctBy { it.id }.size)
    }
}
