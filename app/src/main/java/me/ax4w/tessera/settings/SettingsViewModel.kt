// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.util.UUID
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import me.ax4w.tessera.applist.DrawerFolder
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.LaunchKey
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.colorthemes.ColorTheme
import me.ax4w.tessera.colorthemes.CustomColorTheme
import me.ax4w.tessera.colorthemes.CustomColorThemes
import me.ax4w.tessera.iconpacks.PackIcon
import me.ax4w.tessera.lockscreen.CoverScreens
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.MotionIntensity
import me.ax4w.tessera.notifications.NotificationAccess
import me.ax4w.tessera.photos.PhotoRepository
import me.ax4w.tessera.photos.PhotoSource
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TileRepository
import me.ax4w.tessera.ui.tesseraViewModel
import me.ax4w.tessera.weather.TemperatureScale
import me.ax4w.tessera.weather.WeatherLocation
import me.ax4w.tessera.weather.WeatherRepository

/** The [SettingsViewModel] shared by the settings screens of the current activity. */
@Composable
fun settingsViewModel(): SettingsViewModel =
    tesseraViewModel {
        SettingsViewModel(it.settingsRepository, it.weatherRepository, it.notificationAccess, it.photoRepository, it.tileRepository)
    }

/**
 * State holder of the settings screen: exposes the current [LauncherSettings] and forwards
 * changes to the [SettingsRepository].
 *
 * @param weatherRepository source of where "current location" was last found.
 * @param access whether notification access is granted, and the way to grant it.
 * @param photos checked on opening, so a chosen photo folder that was deleted shows as recent photos.
 */
class SettingsViewModel(
    private val repository: SettingsRepository,
    weatherRepository: WeatherRepository,
    private val access: NotificationAccess,
    photos: PhotoRepository,
    private val tiles: TileRepository,
) : ViewModel() {

    init {
        viewModelScope.launch { photos.forgetMissingFolder(repository.settings.first().photoSource) }
    }

    /** The current settings; starts with the defaults until DataStore has loaded. */
    val settings: StateFlow<LauncherSettings> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LauncherSettings())

    /** Name of the place "current location" was last found at, or null until it is known. */
    val detectedPlace: StateFlow<String?> = weatherRepository.detectedPlace
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    /** Whether notification access is granted. */
    val notificationAccessGranted: StateFlow<Boolean> = access.granted

    /** Stores solidColors. */
    fun setSolidColors(value: Boolean) {
        viewModelScope.launch { repository.setSolidColors(value) }
    }

    /** Stores appListSearchBottom. */
    fun setAppListSearchBottom(value: Boolean) {
        viewModelScope.launch { repository.setAppListSearchBottom(value) }
    }

    /** Stores homeSearchBar. */
    fun setHomeSearchBar(value: Boolean) {
        viewModelScope.launch { repository.setHomeSearchBar(value) }
    }

    /** Stores listColorSource. */
    fun setListColorSource(value: TileColorSource) {
        viewModelScope.launch { repository.setListColorSource(value) }
    }

    /** Stores listColors. */
    fun setListColors(value: List<Int>) {
        viewModelScope.launch { repository.setListColors(value) }
    }

    /** Stores searchBarStyle. */
    fun setSearchBarStyle(value: SearchBarStyle) {
        viewModelScope.launch { repository.setSearchBarStyle(value) }
    }

    /** Stores searchBarColor. */
    fun setSearchBarColor(value: Int?) {
        viewModelScope.launch { repository.setSearchBarColor(value) }
    }

    /** Adds a tile to the home screen for each of [apps] that isn't there yet. */
    fun addApps(apps: List<AppKey>) {
        viewModelScope.launch { tiles.pinApps(apps) }
    }

    /** Stores senderPhotos. */
    fun setSenderPhotos(value: Boolean) {
        viewModelScope.launch { repository.setSenderPhotos(value) }
    }

    /** Stores messageLists. */
    fun setMessageLists(value: Boolean) {
        viewModelScope.launch { repository.setMessageLists(value) }
    }

    /** Stores notificationPictures. */
    fun setNotificationPictures(value: Boolean) {
        viewModelScope.launch { repository.setNotificationPictures(value) }
    }

    /** Stores mediaButtons. */
    fun setMediaButtons(value: Boolean) {
        viewModelScope.launch { repository.setMediaButtons(value) }
    }

    /** Stores liveCalendar. */
    fun setLiveCalendar(value: Boolean) {
        viewModelScope.launch { repository.setLiveCalendar(value) }
    }

    /** Stores liveProgress. */
    fun setLiveProgress(value: Boolean) {
        viewModelScope.launch { repository.setLiveProgress(value) }
    }

    /** Stores peopleTiles. */
    fun setPeopleTiles(value: Boolean) {
        viewModelScope.launch { repository.setPeopleTiles(value) }
    }

    /** Stores deviceStats. */
    fun setDeviceStats(value: Boolean) {
        viewModelScope.launch { repository.setDeviceStats(value) }
    }

    /** Stores screenTime. */
    fun setScreenTime(value: Boolean) {
        viewModelScope.launch { repository.setScreenTime(value) }
    }

    /** Stores steps. */
    fun setSteps(value: Boolean) {
        viewModelScope.launch { repository.setSteps(value) }
    }

    /** Pins the chat [shortcut] called [label] as a tile. */
    fun addChat(shortcut: ShortcutKey, label: String) {
        viewModelScope.launch { tiles.pin(TileKind.Shortcut(shortcut, label)) }
    }

    /** Sets light, dark or follow-device. */
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    /** Turns taking Tessera's colors from the wallpaper on or off. */
    fun setUseWallpaperColors(enabled: Boolean) {
        viewModelScope.launch { repository.setUseWallpaperColors(enabled) }
    }

    /** Chooses the color theme drawn while wallpaper colors are off. */
    fun setColorTheme(id: String) {
        viewModelScope.launch { repository.setColorTheme(id) }
    }

    /**
     * Makes a custom theme called [name] as a copy of [base] and chooses it, so the whole settings UI
     * previews it while it is edited. Returns its id at once, before it is stored, so the editor can
     * open right away; the editor waits for the theme to appear.
     */
    fun createColorTheme(base: ColorTheme, name: String): String =
        addColorTheme(CustomColorThemes.create(id = newColorThemeId(), name = name, base = base))

    /** Like [createColorTheme], but makes the theme from [seeds]: a picked color, or a photo's main colors. */
    fun createColorTheme(seeds: List<Int>, name: String): String =
        addColorTheme(CustomColorThemes.fromSeeds(id = newColorThemeId(), name = name, seeds = seeds))

    /** Stores and chooses the new [theme]; returns its id at once (see [createColorTheme]). */
    private fun addColorTheme(theme: CustomColorTheme): String {
        viewModelScope.launch { repository.saveCustomColorTheme(theme, select = true) }
        return theme.id
    }

    /** A fresh id for a custom theme. */
    private fun newColorThemeId(): String = CustomColorThemes.ID_PREFIX + UUID.randomUUID()

    /** Stores the edited custom [theme]. */
    fun saveColorTheme(theme: CustomColorTheme) {
        viewModelScope.launch { repository.saveCustomColorTheme(theme) }
    }

    /** Deletes the custom theme with [id]. */
    fun deleteColorTheme(id: String) {
        viewModelScope.launch { repository.deleteCustomColorTheme(id) }
    }

    /** Sets whether the start screen shows the wallpaper or a solid color. */
    fun setBackgroundMode(mode: BackgroundMode) {
        viewModelScope.launch { repository.setBackgroundMode(mode) }
    }

    /** Sets how much the wallpaper behind the start screen is dimmed. */
    fun setWallpaperDimPercent(percent: Int) {
        viewModelScope.launch { repository.setWallpaperDimPercent(percent) }
    }

    /** Sets how many medium tiles fit side by side on the start screen. */
    fun setTilesPerRow(choice: TilesPerRow) {
        viewModelScope.launch { repository.setTilesPerRow(choice) }
    }

    /** Sets whether the start buttons sit beside the tiles, with two tiles per row. */
    fun setButtonsBesideTiles(enabled: Boolean) {
        viewModelScope.launch { repository.setButtonsBesideTiles(enabled) }
    }

    /** Sets the gap between tiles on the start screen. */
    fun setTileSpacing(spacing: TileSpacing) {
        viewModelScope.launch { repository.setTileSpacing(spacing) }
    }

    /** Sets the tile color mode. */
    fun setTileColorMode(mode: TileColorMode) {
        viewModelScope.launch { repository.setTileColorMode(mode) }
    }

    /** Shows or hides the name on every tile. */
    fun setShowTileLabels(show: Boolean) {
        viewModelScope.launch { repository.setShowTileLabels(show) }
    }

    /** Turns closing apps into their tiles (experimental) on or off. */
    fun setCloseAppsIntoTiles(enabled: Boolean) {
        viewModelScope.launch { repository.setCloseAppsIntoTiles(enabled) }
    }

    /** Sets on which screens the music wallpaper shows the playing cover. */
    fun setLockScreenCover(screens: CoverScreens) {
        viewModelScope.launch { repository.setLockScreenCover(screens) }
    }

    /** Moves the cover on the lock screen wallpaper to [height] percent down the screen. */
    fun setLockScreenCoverHeight(height: Int) {
        viewModelScope.launch { repository.setLockScreenCoverHeight(height) }
    }

    /** Shows or hides the round settings button on the start screen. */
    fun setShowSettingsButton(show: Boolean) {
        viewModelScope.launch { repository.setShowSettingsButton(show) }
    }

    /** Shows or hides the app search button on the start screen. */
    fun setShowSearchButton(show: Boolean) {
        viewModelScope.launch { repository.setShowSearchButton(show) }
    }

    /** Shows or hides the "All apps" button on the start screen. */
    fun setShowAllAppsButton(show: Boolean) {
        viewModelScope.launch { repository.setShowAllAppsButton(show) }
    }

    /**
     * See [SettingsRepository.setTileGaps]. Switching gaps off forgets the saved cells, so switching
     * them on again starts from what is on screen then, not from an older arrangement.
     */
    fun setTileGaps(enabled: Boolean) {
        viewModelScope.launch {
            tileGapsWrites.withLock {
                if (!enabled) tiles.forgetStartCells()
                repository.setTileGaps(enabled)
            }
        }
    }

    /** Keeps quick switches of the tile gaps setting in order, so the last one wins. */
    private val tileGapsWrites = Mutex()

    /** Shows or hides the app's shortcuts on large app tiles. */
    fun setLargeTileShortcuts(show: Boolean) {
        viewModelScope.launch { repository.setLargeTileShortcuts(show) }
    }

    /** Themes the icons of large tiles' shortcut buttons, or keeps them in their own colors. */
    fun setThemeTileShortcuts(themed: Boolean) {
        viewModelScope.launch { repository.setThemeTileShortcuts(themed) }
    }

    /** Turns themed (tinted) app icons on or off; off shows every app's full-color icon. */
    fun setThemeAllAppIcons(enabled: Boolean) {
        viewModelScope.launch { repository.setThemeAllAppIcons(enabled) }
    }

    /** Chooses the icon pack by package name; null selects none. */
    fun setIconPack(packPackage: String?) {
        viewModelScope.launch { repository.setIconPack(packPackage) }
    }

    /** Turns focusing the app list's search field when the list is opened on or off. */
    fun setSearchOnOpen(enabled: Boolean) {
        viewModelScope.launch { repository.setSearchOnOpen(enabled) }
    }

    /** Picks where tile colors come from. */
    fun setTileColorSource(source: TileColorSource) {
        viewModelScope.launch { repository.setTileColorSource(source) }
    }

    /** Stores the user's own tile colors. */
    fun setCustomTileColors(colors: List<Int>) {
        viewModelScope.launch { repository.setCustomTileColors(colors) }
    }

    /** Stores the app list's folders. */
    fun setDrawerFolders(folders: List<DrawerFolder>) {
        viewModelScope.launch { repository.setDrawerFolders(folders) }
    }

    /** Sets how strong both wallpaper blurs are. */
    fun setBlurStrength(value: Int) {
        viewModelScope.launch { repository.setBlurStrength(value) }
    }

    /** Turns blurring the wallpaper behind the start screen on or off. */
    fun setStartBlur(enabled: Boolean) {
        viewModelScope.launch { repository.setStartBlur(enabled) }
    }

    /** Turns see-through glass tiles over the wallpaper on or off. */
    fun setGlassTiles(enabled: Boolean) {
        viewModelScope.launch { repository.setGlassTiles(enabled) }
    }

    /** Turns showing the wallpaper blurred behind the app list on or off. */
    fun setAppListBlur(enabled: Boolean) {
        viewModelScope.launch { repository.setAppListBlur(enabled) }
    }

    /** Turns the web search row below app search results on or off. */
    fun setWebSearch(enabled: Boolean) {
        viewModelScope.launch { repository.setWebSearch(enabled) }
    }

    /** Shows or hides the app list's letter slider. */
    fun setLetterSlider(enabled: Boolean) {
        viewModelScope.launch { repository.setLetterSlider(enabled) }
    }

    /** Turns expressive (springier, bouncier) motion on or off. */
    fun setExpressiveMotion(enabled: Boolean) {
        viewModelScope.launch { repository.setExpressiveMotion(enabled) }
    }

    /** Sets how bouncy expressive motion is. */
    fun setMotionIntensity(intensity: MotionIntensity) {
        viewModelScope.launch { repository.setMotionIntensity(intensity) }
    }

    /** Sets how long "Opening apps" holds a launch while the tiles leave. */
    fun setOpenAppsDelay(millis: Int) {
        viewModelScope.launch { repository.setOpenAppsDelay(millis) }
    }

    /** Turns one expressive [effect] on or off. */
    fun setExpressiveEffect(effect: ExpressiveEffect, enabled: Boolean) {
        viewModelScope.launch { repository.setExpressiveEffect(effect, enabled) }
    }

    /** Shows or hides folder names on the start screen and in the app list. */
    fun setHideFolderNames(value: Boolean) {
        viewModelScope.launch { repository.setHideFolderNames(value) }
    }

    /** Sets the space above the first row of tiles. */
    fun setTopSpacingDp(value: Int) {
        viewModelScope.launch { repository.setTopSpacingDp(value) }
    }

    /** Shows the app list as an icon grid. */
    fun setAppDrawerGrid(value: Boolean) {
        viewModelScope.launch { repository.setAppDrawerGrid(value) }
    }

    /** Sets the columns of the app drawer grid. */
    fun setDrawerColumns(value: Int) {
        viewModelScope.launch { repository.setDrawerColumns(value) }
    }

    /** Sets the icon size of the app drawer grid. */
    fun setDrawerIconSizeDp(value: Int) {
        viewModelScope.launch { repository.setDrawerIconSizeDp(value) }
    }

    /** Shows or hides names in the app drawer grid. */
    fun setDrawerLabels(value: Boolean) {
        viewModelScope.launch { repository.setDrawerLabels(value) }
    }

    /** Sets the corner for notification counts on tiles. */
    fun setBadgeCorner(corner: BadgeCorner) {
        viewModelScope.launch { repository.setBadgeCorner(corner) }
    }

    /** Sets what app tiles show of their notifications. */
    fun setNotificationDisplay(display: NotificationDisplay) {
        viewModelScope.launch { repository.setNotificationDisplay(display) }
    }

    /** Opens the system screen where the user grants notification access. */
    fun notificationAccessIntent(): Intent = access.settingsIntent()

    /** Asks the system again whether notification access is granted, e.g. after returning from its screen. */
    fun refreshNotificationAccess() = access.refresh()

    /** Turns the photo slideshow on gallery app tiles on or off. */
    fun setLivePhotos(enabled: Boolean) {
        viewModelScope.launch { repository.setLivePhotos(enabled) }
    }

    /** Sets where the photo slideshow takes its photos from. */
    fun setPhotoSource(source: PhotoSource) {
        viewModelScope.launch { repository.setPhotoSource(source) }
    }

    /** Turns colors from music on or off. */
    fun setMusicColors(enabled: Boolean) {
        viewModelScope.launch { repository.setMusicColors(enabled) }
    }

    /** Turns taking the cover's colors for the launcher on or off. */
    fun setMusicTileColors(enabled: Boolean) {
        viewModelScope.launch { repository.setMusicTileColors(enabled) }
    }

    /** Turns now-playing info on media app tiles on or off. */
    fun setLiveMedia(enabled: Boolean) {
        viewModelScope.launch { repository.setLiveMedia(enabled) }
    }

    /** Turns the weather tile's forecast faces on or off. */
    fun setLiveWeather(enabled: Boolean) {
        viewModelScope.launch { repository.setLiveWeather(enabled) }
    }

    /** Sets where the weather tile shows the weather for. */
    fun setWeatherLocation(location: WeatherLocation) {
        viewModelScope.launch { repository.setWeatherLocation(location) }
    }

    /** Sets the unit of the weather tile's temperatures. */
    fun setTemperatureUnit(unit: TemperatureScale) {
        viewModelScope.launch { repository.setTemperatureUnit(unit) }
    }

    /** Shows [icon] for the app or pinned shortcut [key]; null gives it back the icon it has without a choice. */
    fun setAppIcon(key: LaunchKey, icon: PackIcon?) {
        viewModelScope.launch { repository.setAppIcon(key, icon) }
    }

    /** Shows [key] in the app list again. */
    fun unhideApp(key: AppKey) {
        viewModelScope.launch { repository.setAppHidden(key, hidden = false) }
    }

    private companion object {
        /** Keeps the upstream flow alive across configuration changes. */
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
