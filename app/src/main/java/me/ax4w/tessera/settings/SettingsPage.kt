// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * The pages of the settings UI, as a tree: the main list leads to one page per topic, and some
 * topics lead on to a picker or list of their own. Back returns to [parent], so a picker opened
 * from a topic page goes back to that page, not to the main list (see [backFrom] for links).
 *
 * Pure, so the navigation rules are unit-tested; [SettingsApp] draws the pages.
 */
internal enum class SettingsPage {
    Main,
    Colors,
    StartScreen,
    Icons,
    Motion,
    AppList,
    LiveTiles,
    Weather,
    Backup,
    About,
    IconPacks,
    AppIcons,
    PhotoFolders,
    CitySearch,
    Libraries,
    HiddenApps,
    ColorThemes,
    ColorThemeEditor,
    Experimental,
    Changelog,
    LockScreenMusic,
    ;

    /** The page back leads to, or null for the main list, where back leaves settings. */
    val parent: SettingsPage?
        get() = when (this) {
            Main -> null
            Colors, StartScreen, Icons, Motion, AppList, LiveTiles, Weather, Backup, Experimental, About -> Main
            IconPacks -> Icons
            AppIcons -> IconPacks
            ColorThemes -> Colors
            ColorThemeEditor -> ColorThemes
            PhotoFolders -> LiveTiles
            CitySearch -> Weather
            Libraries, Changelog -> About
            HiddenApps -> AppList
            LockScreenMusic -> Experimental
        }

    /** Steps below the main list; a deeper page slides in from the end, a shallower one from the start. */
    val depth: Int get() = generateSequence(parent) { it.parent }.count()

    companion object {
        /** The topic pages the main list leads to, in order. */
        val topics: List<SettingsPage> = listOf(
            Colors, StartScreen, Icons, Motion, AppList, LiveTiles, Weather, Backup, Experimental, About,
        )

        /**
         * Where back leads from [page] when settings was opened on [entry]: nowhere (leave
         * settings) from the entry page itself, else the page's [parent]. A link from a tile opens
         * its topic as the entry, so back returns to the tile rather than to the main list.
         */
        fun backFrom(page: SettingsPage, entry: SettingsPage): SettingsPage? = if (page == entry) null else page.parent

        /** The page a link from elsewhere in Tessera opens: the target's topic, else the main list. */
        fun forTarget(target: SettingsTarget?): SettingsPage = when (target) {
            SettingsTarget.LiveTiles -> LiveTiles
            SettingsTarget.Weather -> Weather
            null -> Main
        }
    }
}
