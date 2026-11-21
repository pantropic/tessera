// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Sanity checks for the hand-maintained [openSourceLibraries] list. */
class OpenSourceLibrariesTest {

    /** Every entry must be displayable. */
    @Test
    fun `no entry has a blank field`() {
        openSourceLibraries.forEach {
            assertTrue("blank name in $it", it.name.isNotBlank())
            assertTrue("blank license in $it", it.license.isNotBlank())
        }
    }

    /** A library listed twice would be a copy-paste mistake. */
    @Test
    fun `names are unique`() {
        val names = openSourceLibraries.map { it.name }
        assertEquals(names.distinct(), names)
    }

    /** The list must not silently become empty. */
    @Test
    fun `list is not empty`() {
        assertFalse(openSourceLibraries.isEmpty())
    }
}
