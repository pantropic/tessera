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
        val apps = mapOf(browser to "Browser", notes to "notes")
        val targets = IconTarget.listOf(apps, mapOf(webApp to "Mastodon"), String.CASE_INSENSITIVE_ORDER)
        assertEquals(listOf(browser, webApp, notes), targets.map { it.key })
    }

    /** Two rows with the same id would crash the list. */
    @Test
    fun `an app and a shortcut never share an id`() {
        val targets = IconTarget.listOf(mapOf(browser to "Browser"), mapOf(webApp to "Browser"), String.CASE_INSENSITIVE_ORDER)
        assertEquals(2, targets.distinctBy { it.id }.size)
    }
}
