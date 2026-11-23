// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Tests the pure rules for hidden apps: storage form and the two filters. */
class HiddenAppsTest {

    private val chrome = AppKey("com.chrome", "Main", 0)
    private val workChrome = chrome.copy(userSerial = 10)
    private val maps = AppKey("com.maps", "Main", 0)
    private val all = listOf(chrome, workChrome, maps)

    /** A key survives being stored and read back, profile included. */
    @Test
    fun `keys round trip`() {
        assertEquals(chrome, HiddenApps.decode(HiddenApps.encode(chrome)))
        assertEquals(workChrome, HiddenApps.decode(HiddenApps.encode(workChrome)))
    }

    /** Unreadable stored values are ignored instead of failing. */
    @Test
    fun `garbage is skipped`() {
        assertNull(HiddenApps.decode("not json"))
        assertEquals(setOf(maps), HiddenApps.decodeAll(setOf("{", HiddenApps.encode(maps))))
    }

    /** Hiding the personal copy leaves the work copy listed. */
    @Test
    fun `visible leaves out only the hidden profile copy`() {
        assertEquals(listOf(workChrome, maps), HiddenApps.visible(all, setOf(chrome)) { it })
        assertEquals(all, HiddenApps.visible(all, emptySet()) { it })
    }

    /** The management page lists hidden apps that are installed; stored keys of removed apps are not listed. */
    @Test
    fun `installed hidden ignores uninstalled apps`() {
        val installed = listOf(chrome, maps)
        assertEquals(listOf(maps), HiddenApps.installedHidden(installed, setOf(maps, workChrome)) { it })
        assertEquals(emptyList<AppKey>(), HiddenApps.installedHidden(installed, emptySet()) { it })
    }
}
