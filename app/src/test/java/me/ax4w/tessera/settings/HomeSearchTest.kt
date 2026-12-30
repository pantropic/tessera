// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests for how [HomeSearch] is read from the stored settings. */
class HomeSearchTest {

    private val choice = stringPreferencesKey("home_search")
    private val oldBar = booleanPreferencesKey("home_search_bar")
    private val oldBottom = booleanPreferencesKey("app_list_search_bottom")

    private fun read(vararg pairs: Preferences.Pair<*>): HomeSearch =
        SettingsRepository.readSettings(preferencesOf(*pairs)).homeSearch

    @Test
    fun `every choice is stored by name`() {
        for (search in HomeSearch.entries) assertEquals(search, read(choice to search.name))
    }

    @Test
    fun `nothing floats by default or for an unknown name`() {
        assertEquals(HomeSearch.Off, read())
        assertEquals(HomeSearch.Off, read(choice to "Sideways"))
    }

    @Test
    fun `the switches it replaced turn into the bar until something is chosen`() {
        assertEquals(HomeSearch.Bar, read(oldBar to true))
        assertEquals(HomeSearch.Bar, read(oldBottom to true))
        assertEquals(HomeSearch.Off, read(oldBar to true, choice to HomeSearch.Off.name))
    }
}
