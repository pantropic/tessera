// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for [isSearchableCityQuery]. */
class CitySearchTest {

    @Test
    fun needsAtLeastTwoCharacters() {
        assertFalse(isSearchableCityQuery(""))
        assertFalse(isSearchableCityQuery("B"))
        assertTrue(isSearchableCityQuery("Bo"))
        assertTrue(isSearchableCityQuery("Berlin"))
    }

    @Test
    fun surroundingSpacesDoNotCount() {
        assertFalse(isSearchableCityQuery("  B  "))
        assertFalse(isSearchableCityQuery("    "))
        assertTrue(isSearchableCityQuery(" Bo "))
    }
}
