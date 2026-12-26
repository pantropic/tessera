// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * The pages of the settings UI, as a tree: the main list leads to one page per topic, and some
 * topics lead on to a page, picker or list of their own. Back returns to [parent], so a picker opened
 * from a topic page goes back to that page, not to the main list (see [backFrom] for links and search).
 *
 * Pure, so the navigation rules are unit-tested; [SettingsApp] draws the pages.
 */
internal enum class SettingsPage {
    Main,
    Colors,
    Background,
    Icons,
    Motion,
    Tiles,
    StartButtons,
    AppList,
    Notifications,
    LiveTiles,
    Weather,
    Backup,
    Experimental,
    About,
    ColorThemes,
    ColorThemeEditor,
    MusicColors,
    IconPacks,
    AppIcons,
    MotionEffects,
    HiddenApps,
    PhotoFolders,
    CitySearch,
    LockScreenMusic,
    Changelog,
    Libraries,
    ;

    /** The page back leads to, or null for the main list, where back leaves settings. */
    val parent: SettingsPage?
        get() = when (this) {
            Main -> null
            Colors, Background, Icons, Motion, Tiles, StartButtons, AppList, Notifications, LiveTiles, Weather, Backup, Experimental,
            About,
            -> Main
            ColorThemes, MusicColors -> Colors
            ColorThemeEditor -> ColorThemes
            IconPacks -> Icons
            AppIcons -> IconPacks
            MotionEffects -> Motion
            HiddenApps -> AppList
            PhotoFolders -> LiveTiles
            CitySearch -> Weather
            LockScreenMusic -> Experimental
            Changelog, Libraries -> About
        }

    /** Steps below the main list; a deeper page slides in from the end, a shallower one from the start. */
    val depth: Int get() = generateSequence(parent) { it.parent }.count()

    companion object {
        /** The topic pages the main list leads to, in order. */
        val topics: List<SettingsPage> = SettingsGroup.entries.flatMap { it.topics }

        /**
         * Where back leads from [page] when settings was opened on [entry]: nowhere (leave
         * settings) from the entry page itself, else the page's [parent]. A link from a tile opens
         * its topic as the entry, so back returns to the tile rather than to the main list. From [found],
         * the page a search result opened, back returns to the results on the main list.
         */
        fun backFrom(page: SettingsPage, entry: SettingsPage, found: SettingsPage? = null): SettingsPage? = when (page) {
            entry -> null
            found -> Main
            else -> page.parent
        }

        /** The page a link from elsewhere in Tessera opens: the target's topic, else the main list. */
        fun forTarget(target: SettingsTarget?): SettingsPage = when (target) {
            SettingsTarget.LiveTiles -> LiveTiles
            SettingsTarget.Weather -> Weather
            null -> Main
        }
    }
}

/**
 * The groups of the main list, in order, so its topics can be scanned by what they are about.
 *
 * @property topics the topic pages of the group, in order.
 */
internal enum class SettingsGroup(val topics: List<SettingsPage>) {
    /** What Tessera looks like everywhere. */
    Look(listOf(SettingsPage.Colors, SettingsPage.Background, SettingsPage.Icons, SettingsPage.Motion)),

    /** What is where on the home screen. */
    HomeScreen(listOf(SettingsPage.Tiles, SettingsPage.StartButtons, SettingsPage.AppList)),

    /** What tiles show besides their icon. */
    OnTiles(listOf(SettingsPage.Notifications, SettingsPage.LiveTiles, SettingsPage.Weather)),

    /** The app itself. */
    Tessera(listOf(SettingsPage.Backup, SettingsPage.Experimental, SettingsPage.About)),
}
