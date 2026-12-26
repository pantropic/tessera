// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.colorthemes.BuiltInColorTheme
import me.ax4w.tessera.colorthemes.CustomColorTheme
import me.ax4w.tessera.iconpacks.PackIcon
import me.ax4w.tessera.lockscreen.CoverScreens
import me.ax4w.tessera.lockscreen.PictureFit
import me.ax4w.tessera.motion.ExpressiveMotion
import me.ax4w.tessera.photos.PhotoSource
import me.ax4w.tessera.weather.TemperatureScale
import me.ax4w.tessera.weather.WeatherLocation

/**
 * All user preferences of the launcher, as one immutable snapshot.
 *
 * Add new settings here with a default value; [SettingsRepository] maps each field to a
 * DataStore key.
 *
 * @property themeMode light, dark, or following the device.
 * @property useWallpaperColors whether Tessera takes its colors from the wallpaper (Material You); off
 *   draws [colorTheme] instead. On by default.
 * @property colorTheme id of the chosen color theme, built-in or custom; only used with
 *   [useWallpaperColors] off. An id that no longer exists shows the default theme
 *   ([me.ax4w.tessera.colorthemes.resolveColorTheme]).
 * @property customColorThemes the color themes the user made, in the order they were created.
 * @property tileColorMode how the palette colors are applied to tiles and the start buttons.
 * @property musicColors whether the launcher follows the music while something plays ("Colors from music"):
 *   the parts below, from the cover. Off by default. Needs notification access.
 * @property musicTileColors whether, with [musicColors] on, the launcher takes the cover's colors instead of
 *   the wallpaper colors or the color theme.
 * @property showTileLabels whether tiles show their name. Screen readers announce tiles either way.
 * @property showSettingsButton whether the start screen shows the round settings button.
 *   Without it, settings open by touching and holding an empty spot.
 * @property showSearchButton whether the start screen offers a shortcut to app search.
 * @property showAllAppsButton whether the start screen shows the "All apps" button.
 *   Without it, the app list is a swipe away.
 * @property tileGaps whether tiles stay on the cell they are dropped on, leaving empty spots beside them
 *   ([me.ax4w.tessera.tiles.placeStartTiles]); off packs them in order with no gaps.
 * @property largeTileShortcuts whether large app tiles show the app's shortcuts ("New message") as buttons.
 * @property themeTileShortcuts whether those buttons' icons are themed like app icons (while [themeAllAppIcons]
 *   is on); off keeps them in their own colors, so contacts can be told apart.
 * @property searchOnOpen whether swiping to the app list focuses its search field and opens the
 *   keyboard, so typing can start right away.
 * @property appListBlur whether the app list lets the wallpaper show through, blurred by the
 *   system, instead of covering it with a solid surface. Honoured only where the system allows
 *   cross-window blur.
 * @property webSearch whether app search offers to search DuckDuckGo for the query in the default
 *   browser. Nothing is sent until the user picks that row.
 * @property letterSlider whether the app list shows a strip of its section letters beside the list, to
 *   slide a thumb along and jump to a letter (as in Niagara); the jump grid and search stay either way.
 * @property themeAllAppIcons whether app icons are themed: tinted glyphs (the app's own themed icon,
 *   else one Tessera generates) instead of the app's full-color icon. The stored key keeps its
 *   old name; the setting is called "Theme app icons".
 * @property iconPack package of the chosen icon pack, or null for none. A pack that is no longer
 *   installed is reset to null by [me.ax4w.tessera.iconpacks.IconStyleSync].
 * @property appIcons the icons the user picked for single apps, which win over [iconPack] (see
 *   [me.ax4w.tessera.iconpacks.ChosenIcons]).
 * @property notificationDisplay what app tiles show of their notifications: previews, only a count,
 *   or nothing. Needs notification access.
 * @property badgeCorner where notification counts sit on app and folder tiles.
 * @property livePhotos whether gallery app tiles cycle through the device's photos; off keeps
 *   them static. Overrides the per-tile slideshow switches.
 * @property photoSource where the slideshow takes its photos from.
 * @property liveWeather whether the weather tile cycles to the day's high/low and the next hours;
 *   off keeps it on the current temperature.
 * @property liveMedia whether a media app's tile shows the cover of what it's playing; off keeps it
 *   static. Needs notification access.
 * @property weatherLocation where the weather tile shows the weather for; null until the user
 *   chooses.
 * @property temperatureUnit the unit of the weather tile's temperatures.
 * @property backgroundMode what is behind the start screen's tiles: the wallpaper or a solid color.
 * @property wallpaperDimPercent how much the wallpaper behind the start screen is darkened, 0 to
 *   [MAX_WALLPAPER_DIM_PERCENT]; only used with [BackgroundMode.Wallpaper].
 * @property startBlur whether the wallpaper behind the start screen is blurred by the system; only
 *   used with [BackgroundMode.Wallpaper] and where the system allows cross-window blur.
 * @property glassTiles whether start tiles are see-through over the wallpaper, like glass (frosted
 *   when [startBlur] is on too); only used with [BackgroundMode.Wallpaper].
 * @property tileDensity how many tiles fit across the start screen.
 * @property scaleLargeBadges whether badges grow with tiles at Large density.
 * @property buttonsBesideTiles whether the start buttons sit beside the tiles at Large density.
 * @property tileSpacing the gap between tiles on the start screen.
 * @property expressiveMotion whether animations are springier and bouncier than the standard
 *   Material motion, how much so, and where (see [ExpressiveMotion]). On by default, every effect on; a
 *   user who switched it off keeps it off.
 * @property closeAppsIntoTiles whether swiping home from an app shrinks its window into the app's tile
 *   (experimental: answers the system's unofficial GestureNavContract, which only some systems ask).
 *   Off by default.
 * @property lockScreenCover on which screens the music wallpaper (Experimental) shows the playing cover itself in
 *   front of its blur. Off by default: the system's media player on the lock screen shows the cover already.
 * @property lockScreenCoverHeight where that cover sits, in percent from touching the top of the screen to
 *   touching the bottom ([PictureFit.COVER_HEIGHTS]).
 * @property hiddenApps the apps hidden from the app list, as serialized keys (see
 *   [me.ax4w.tessera.apps.HiddenApps]). Hiding never touches the start screen.
 * @property appNames the names the user gave apps, shown in place of their own (see
 *   [me.ax4w.tessera.apps.AppNames]).
 * @property onboardingCompleted whether the first-run setup was finished (or skipped because the
 *   start screen already existed).
 */
data class LauncherSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val useWallpaperColors: Boolean = true,
    val colorTheme: String = BuiltInColorTheme.Default.id,
    val customColorThemes: List<CustomColorTheme> = emptyList(),
    val tileColorMode: TileColorMode = TileColorMode.Mixed,
    val musicColors: Boolean = false,
    val musicTileColors: Boolean = true,
    val showTileLabels: Boolean = true,
    val showSettingsButton: Boolean = true,
    val showSearchButton: Boolean = false,
    val showAllAppsButton: Boolean = true,
    val tileGaps: Boolean = false,
    val largeTileShortcuts: Boolean = true,
    val themeTileShortcuts: Boolean = true,
    val themeAllAppIcons: Boolean = true,
    val searchOnOpen: Boolean = false,
    val appListBlur: Boolean = false,
    val webSearch: Boolean = false,
    val letterSlider: Boolean = true,
    val iconPack: String? = null,
    val appIcons: Map<AppKey, PackIcon> = emptyMap(),
    val badgeCorner: BadgeCorner = BadgeCorner.TopEnd,
    val notificationDisplay: NotificationDisplay = NotificationDisplay.Previews,
    val livePhotos: Boolean = true,
    val photoSource: PhotoSource = PhotoSource.Recent,
    val liveMedia: Boolean = true,
    val liveWeather: Boolean = true,
    val weatherLocation: WeatherLocation? = null,
    val temperatureUnit: TemperatureScale = TemperatureScale.Celsius,
    val backgroundMode: BackgroundMode = BackgroundMode.Wallpaper,
    val wallpaperDimPercent: Int = 0,
    val startBlur: Boolean = false,
    val glassTiles: Boolean = false,
    val tileDensity: TileDensity = TileDensity.Medium,
    val scaleLargeBadges: Boolean = false,
    val buttonsBesideTiles: Boolean = false,
    val tileSpacing: TileSpacing = TileSpacing.Normal,
    val expressiveMotion: ExpressiveMotion = ExpressiveMotion(enabled = true),
    val closeAppsIntoTiles: Boolean = false,
    val lockScreenCover: CoverScreens = CoverScreens.Off,
    val lockScreenCoverHeight: Int = PictureFit.DEFAULT_COVER_HEIGHT,
    val hiddenApps: Set<String> = emptySet(),
    val appNames: Map<AppKey, String> = emptyMap(),
    val onboardingCompleted: Boolean = false,
) {
    /** Whether the shortcut button theming switch means anything: buttons are on and icons themed. */
    val offersShortcutTheming: Boolean get() = largeTileShortcuts && themeAllAppIcons
}
