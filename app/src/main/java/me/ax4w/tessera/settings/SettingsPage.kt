// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * The pages of the settings UI, as a tree: the main list leads to one page per topic, and some
 * topics lead on to a picker or list of their own. Back always returns to [parent], so a picker
 * opened from a topic page goes back to that page, not to the main list.
 *
 * Pure, so the navigation rules are unit-tested; [SettingsApp] draws the pages.
 */
internal enum class SettingsPage {
    Main,
    Appearance,
    Tiles,
    AppList,
    LiveTiles,
    Weather,
    About,
    IconPacks,
    PhotoFolders,
    CitySearch,
    Libraries,
    ;

    /** The page back leads to, or null for the main list, where back leaves settings. */
    val parent: SettingsPage?
        get() = when (this) {
            Main -> null
            Appearance, Tiles, AppList, LiveTiles, Weather, About -> Main
            IconPacks -> Tiles
            PhotoFolders -> LiveTiles
            CitySearch -> Weather
            Libraries -> About
        }

    /** Steps below the main list; a deeper page slides in from the end, a shallower one from the start. */
    val depth: Int get() = generateSequence(parent) { it.parent }.count()

    companion object {
        /** The topic pages the main list leads to, in order. */
        val topics: List<SettingsPage> = listOf(Appearance, Tiles, AppList, LiveTiles, Weather, About)

        /** The page a link from elsewhere in Tessera opens: the target's topic, else the main list. */
        fun forTarget(target: SettingsTarget?): SettingsPage = when (target) {
            SettingsTarget.LiveTiles -> LiveTiles
            SettingsTarget.Weather -> Weather
            null -> Main
        }
    }
}
