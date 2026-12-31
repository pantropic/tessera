// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.app.UiModeManager
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import me.ax4w.tessera.applist.DrawerFolder
import me.ax4w.tessera.applist.decodeDrawerFolders
import me.ax4w.tessera.applist.encodeDrawerFolders
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.AppNames
import me.ax4w.tessera.apps.HiddenApps
import me.ax4w.tessera.apps.LaunchKey
import me.ax4w.tessera.backup.BackupSetting
import me.ax4w.tessera.backup.applyTo
import me.ax4w.tessera.backup.toBackupSettings
import me.ax4w.tessera.colorthemes.CustomColorTheme
import me.ax4w.tessera.colorthemes.CustomColorThemes
import me.ax4w.tessera.iconpacks.ChosenIcons
import me.ax4w.tessera.iconpacks.IconPackInfo
import me.ax4w.tessera.iconpacks.PackIcon
import me.ax4w.tessera.lockscreen.CoverScreens
import me.ax4w.tessera.lockscreen.PictureFit
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.ExpressiveMotion
import me.ax4w.tessera.motion.MotionIntensity
import me.ax4w.tessera.motion.openAppsDelayMillis
import me.ax4w.tessera.photos.PhotoSource
import me.ax4w.tessera.weather.TemperatureScale
import me.ax4w.tessera.weather.WeatherLocation

private val Context.settingsStore: DataStore<Preferences> by preferencesDataStore(
    name = "settings",
    // A damaged file would otherwise stop the home screen at every start; the defaults are the lesser harm.
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
)

/**
 * Reads and writes [LauncherSettings].
 *
 * Backed by DataStore Preferences, so changes made on the settings screen reach the start
 * screen immediately through [settings].
 */
class SettingsRepository(context: Context) {

    private val store = context.settingsStore
    private val uiModeManager = context.getSystemService(UiModeManager::class.java)

    /** The current settings; emits again after every change. */
    val settings: Flow<LauncherSettings> = store.data.map(::readSettings)

    /**
     * Sets light, dark or follow-device and applies it to the whole app at once. The system
     * remembers the app's night mode itself, so it is already in effect on the next start, before
     * any setting has been read.
     */
    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[Keys.THEME_MODE] = mode.name }
        uiModeManager.setApplicationNightMode(mode.nightMode)
    }

    /**
     * Re-applies the stored theme mode. The system can drop the app's night mode (it does when
     * the app is reinstalled), so this runs at every app start; it changes nothing when the mode
     * is already in effect.
     */
    suspend fun applyStoredThemeMode() {
        uiModeManager.setApplicationNightMode(settings.first().themeMode.nightMode)
    }

    /** Turns taking Tessera's colors from the wallpaper on or off; off draws the chosen color theme. */
    suspend fun setUseWallpaperColors(enabled: Boolean) {
        store.edit { it[Keys.USE_WALLPAPER_COLORS] = enabled }
    }

    /** Chooses the color theme drawn while wallpaper colors are off, by its id. */
    suspend fun setColorTheme(id: String) {
        store.edit { it[Keys.COLOR_THEME] = id }
    }

    /**
     * Stores [theme], replacing the custom theme with its id or adding it after the others, and
     * chooses it too if [select]. One transaction, so concurrent edits never lose a theme.
     */
    suspend fun saveCustomColorTheme(theme: CustomColorTheme, select: Boolean = false) {
        store.edit {
            val themes = CustomColorThemes.decode(it[Keys.CUSTOM_COLOR_THEMES])
            it[Keys.CUSTOM_COLOR_THEMES] = CustomColorThemes.encode(CustomColorThemes.upsert(themes, theme))
            if (select) it[Keys.COLOR_THEME] = theme.id
        }
    }

    /** Deletes the custom theme with [id]; if it was chosen, the choice goes back to the default theme. */
    suspend fun deleteCustomColorTheme(id: String) {
        store.edit {
            val themes = CustomColorThemes.decode(it[Keys.CUSTOM_COLOR_THEMES])
            it[Keys.CUSTOM_COLOR_THEMES] = CustomColorThemes.encode(themes.filterNot { theme -> theme.id == id })
            if (it[Keys.COLOR_THEME] == id) it.remove(Keys.COLOR_THEME)
        }
    }

    /** Chooses how tiles and the start buttons use the active palette. */
    suspend fun setTileColorMode(mode: TileColorMode) {
        store.edit { it[Keys.TILE_COLOR_MODE] = mode.name }
    }

    /** Shows or hides the name on every tile. */
    suspend fun setShowTileLabels(show: Boolean) {
        store.edit { it[Keys.SHOW_TILE_LABELS] = show }
    }

    /** Turns closing apps into their tiles (experimental) on or off. */
    suspend fun setCloseAppsIntoTiles(enabled: Boolean) {
        store.edit { it[Keys.CLOSE_APPS_INTO_TILES] = enabled }
    }

    /** Sets on which screens the music wallpaper shows the playing cover. */
    suspend fun setLockScreenCover(screens: CoverScreens) {
        store.edit { it[Keys.LOCK_SCREEN_COVER] = screens.name }
    }

    /** Moves the cover on the lock screen wallpaper to [height] percent down the screen. */
    suspend fun setLockScreenCoverHeight(height: Int) {
        store.edit { it[Keys.LOCK_SCREEN_COVER_HEIGHT] = height.coerceIn(PictureFit.COVER_HEIGHTS) }
    }

    /** Shows or hides the round settings button on the start screen. */
    suspend fun setShowSettingsButton(show: Boolean) {
        store.edit { it[Keys.SHOW_SETTINGS_BUTTON] = show }
    }

    /** Shows or hides the app search button on the start screen. */
    suspend fun setShowSearchButton(show: Boolean) {
        store.edit { it[Keys.SHOW_SEARCH_BUTTON] = show }
    }

    /** Shows or hides the "All apps" button on the start screen. */
    suspend fun setShowAllAppsButton(show: Boolean) {
        store.edit { it[Keys.SHOW_ALL_APPS_BUTTON] = show }
    }

    /** Lets tiles stay where they are dropped, with empty spots beside them, or packs them without gaps. */
    suspend fun setTileGaps(enabled: Boolean) {
        store.edit { it[Keys.TILE_GAPS] = enabled }
    }

    /** Shows or hides the app's shortcuts on large app tiles. */
    suspend fun setLargeTileShortcuts(show: Boolean) {
        store.edit { it[Keys.LARGE_TILE_SHORTCUTS] = show }
    }

    /** Themes the icons of large tiles' shortcut buttons, or keeps them in their own colors. */
    suspend fun setThemeTileShortcuts(themed: Boolean) {
        store.edit { it[Keys.THEME_TILE_SHORTCUTS] = themed }
    }

    /** Turns themed (tinted) app icons on or off; off shows every app's full-color icon. */
    suspend fun setThemeAllAppIcons(enabled: Boolean) {
        store.edit { it[Keys.THEME_ALL_APP_ICONS] = enabled }
    }

    /** Chooses the icon pack by package name; null selects none. */
    suspend fun setIconPack(packPackage: String?) {
        store.edit { if (packPackage == null) it.remove(Keys.ICON_PACK) else it[Keys.ICON_PACK] = packPackage }
    }

    /** Shows [icon] for the app or pinned shortcut [key]; null gives it back the icon it has without a choice. Edited in one transaction. */
    suspend fun setAppIcon(key: LaunchKey, icon: PackIcon?) {
        store.edit {
            val current = ChosenIcons.decode(it[Keys.APP_ICONS])
            val icons = if (icon == null) current - key else current + (key to icon)
            if (icons.isEmpty()) it.remove(Keys.APP_ICONS) else it[Keys.APP_ICONS] = ChosenIcons.encode(icons)
        }
    }

    /** Turns focusing the app list's search field when the list is opened on or off. */
    suspend fun setSearchOnOpen(enabled: Boolean) {
        store.edit { it[Keys.SEARCH_ON_OPEN] = enabled }
    }

    /** Picks where tile colors come from. */
    suspend fun setTileColorSource(source: TileColorSource) {
        store.edit { it[Keys.TILE_COLOR_SOURCE] = source.name }
    }

    /** Stores the user's own tile colors. */
    suspend fun setCustomTileColors(colors: List<Int>) {
        store.edit { it[Keys.CUSTOM_TILE_COLORS] = colors.take(MAX_CUSTOM_TILE_COLORS).joinToString(",") }
    }

    /** Stores solidColors. */
    suspend fun setSolidColors(value: Boolean) {
        store.edit { it[Keys.SOLID_COLORS] = value }
    }

    /** Sets what floats on the home screen to search apps. */
    suspend fun setHomeSearch(value: HomeSearch) {
        store.edit { it[Keys.HOME_SEARCH] = value.name }
    }

    /** Sets where the app list's icon colors come from. */
    suspend fun setListColorSource(source: TileColorSource) {
        store.edit { it[Keys.LIST_COLOR_SOURCE] = source.name }
    }

    /** Stores the user's own app list icon colors. */
    suspend fun setListColors(colors: List<Int>) {
        store.edit { it[Keys.LIST_COLORS] = colors.take(MAX_CUSTOM_TILE_COLORS).joinToString(",") }
    }

    /** Sets how the search bar is filled. */
    suspend fun setSearchBarStyle(style: SearchBarStyle) {
        store.edit { it[Keys.SEARCH_BAR_STYLE] = style.name }
    }

    /** Sets the search bar's own color; null goes back to the theme's. */
    suspend fun setSearchBarColor(color: Int?) {
        store.edit { if (color == null) it.remove(Keys.SEARCH_BAR_COLOR) else it[Keys.SEARCH_BAR_COLOR] = color }
    }

    /** Stores the floating search button's size. */
    suspend fun setSearchButtonSize(value: Int) {
        store.edit { it[Keys.SEARCH_BUTTON_SIZE] = value.coerceIn(SEARCH_BUTTON_RANGE) }
    }

    /** Stores senderPhotos. */
    suspend fun setSenderPhotos(value: Boolean) {
        store.edit { it[Keys.SENDER_PHOTOS] = value }
    }

    /** Stores messageLists. */
    suspend fun setMessageLists(value: Boolean) {
        store.edit { it[Keys.MESSAGE_LISTS] = value }
    }

    /** Stores notificationPictures. */
    suspend fun setNotificationPictures(value: Boolean) {
        store.edit { it[Keys.NOTIFICATION_PICTURES] = value }
    }

    /** Stores mediaButtons. */
    suspend fun setMediaButtons(value: Boolean) {
        store.edit { it[Keys.MEDIA_BUTTONS] = value }
    }

    /** Stores liveCalendar. */
    suspend fun setLiveCalendar(value: Boolean) {
        store.edit { it[Keys.LIVE_CALENDAR] = value }
    }

    /** Stores liveProgress. */
    suspend fun setLiveProgress(value: Boolean) {
        store.edit { it[Keys.LIVE_PROGRESS] = value }
    }

    /** Stores peopleTiles. */
    suspend fun setPeopleTiles(value: Boolean) {
        store.edit { it[Keys.PEOPLE_TILES] = value }
    }

    /** Stores deviceStats. */
    suspend fun setDeviceStats(value: Boolean) {
        store.edit { it[Keys.DEVICE_STATS] = value }
    }

    /** Stores screenTime. */
    suspend fun setScreenTime(value: Boolean) {
        store.edit { it[Keys.SCREEN_TIME] = value }
    }

    /** Stores the app list's folders. */
    suspend fun setDrawerFolders(folders: List<DrawerFolder>) {
        store.edit { it[Keys.DRAWER_FOLDERS] = encodeDrawerFolders(folders) }
    }

    /** Sets how strong both wallpaper blurs are. */
    suspend fun setBlurStrength(value: Int) {
        store.edit { it[Keys.BLUR_STRENGTH] = value.coerceIn(BLUR_STRENGTH_RANGE) }
    }

    /** Turns blurring the wallpaper behind the start screen on or off. */
    suspend fun setStartBlur(enabled: Boolean) {
        store.edit { it[Keys.START_BLUR] = enabled }
    }

    /** Turns see-through glass tiles over the wallpaper on or off. */
    suspend fun setGlassTiles(enabled: Boolean) {
        store.edit { it[Keys.GLASS_TILES] = enabled }
    }

    /** Turns showing the wallpaper blurred behind the app list on or off. */
    suspend fun setAppListBlur(enabled: Boolean) {
        store.edit { it[Keys.APP_LIST_BLUR] = enabled }
    }

    /** Turns the web search row below app search results on or off. */
    suspend fun setWebSearch(enabled: Boolean) {
        store.edit { it[Keys.WEB_SEARCH] = enabled }
    }

    /** Shows or hides the app list's letter slider. */
    suspend fun setLetterSlider(enabled: Boolean) {
        store.edit { it[Keys.LETTER_SLIDER] = enabled }
    }

    /** Shows or hides folder names on the start screen and in the app list. */
    suspend fun setHideFolderNames(value: Boolean) {
        store.edit { it[Keys.HIDE_FOLDER_NAMES] = value }
    }

    /** Sets the space above the first row of tiles. */
    suspend fun setTopSpacingDp(value: Int) {
        store.edit { it[Keys.TOP_SPACING] = value.coerceIn(TOP_SPACING_RANGE) }
    }

    /** Shows the app list as an icon grid. */
    suspend fun setAppDrawerGrid(value: Boolean) {
        store.edit { it[Keys.APP_DRAWER_GRID] = value }
    }

    /** Sets the columns of the app drawer grid. */
    suspend fun setDrawerColumns(value: Int) {
        store.edit { it[Keys.DRAWER_COLUMNS] = value.coerceIn(DRAWER_COLUMNS_RANGE) }
    }

    /** Sets the icon size of the app drawer grid. */
    suspend fun setDrawerIconSizeDp(value: Int) {
        store.edit { it[Keys.DRAWER_ICON_SIZE] = value.coerceIn(DRAWER_ICON_RANGE) }
    }

    /** Shows or hides names in the app drawer grid. */
    suspend fun setDrawerLabels(value: Boolean) {
        store.edit { it[Keys.DRAWER_LABELS] = value }
    }

    /** Sets the corner for notification counts on tiles. */
    suspend fun setBadgeCorner(corner: BadgeCorner) {
        store.edit { it[Keys.BADGE_CORNER] = corner.name }
    }

    /** Sets what app tiles show of their notifications. */
    suspend fun setNotificationDisplay(display: NotificationDisplay) {
        store.edit { it[Keys.NOTIFICATION_DISPLAY] = display.name }
    }

    /** Turns the photo slideshow on gallery app tiles on or off. */
    suspend fun setLivePhotos(enabled: Boolean) {
        store.edit { it[Keys.LIVE_PHOTOS] = enabled }
    }

    /** Sets where the photo slideshow takes its photos from. */
    suspend fun setPhotoSource(source: PhotoSource) {
        store.edit { it[Keys.PHOTO_SOURCE] = PhotoSource.encode(source) }
    }

    /** Turns colors from music on or off. */
    suspend fun setMusicColors(enabled: Boolean) {
        store.edit { it[Keys.MUSIC_COLORS] = enabled }
    }

    /** Turns taking the cover's colors for the launcher on or off, while colors from music is on. */
    suspend fun setMusicTileColors(enabled: Boolean) {
        store.edit { it[Keys.MUSIC_TILE_COLORS] = enabled }
    }

    /** Turns now-playing info on media app tiles on or off. */
    suspend fun setLiveMedia(enabled: Boolean) {
        store.edit { it[Keys.LIVE_MEDIA] = enabled }
    }

    /** Turns the weather tile's forecast faces on or off. */
    suspend fun setLiveWeather(enabled: Boolean) {
        store.edit { it[Keys.LIVE_WEATHER] = enabled }
    }

    /** Sets where the weather tile shows the weather for; null clears the choice. */
    suspend fun setWeatherLocation(location: WeatherLocation?) {
        store.edit { prefs ->
            val encoded = WeatherLocation.encode(location)
            if (encoded == null) prefs.remove(Keys.WEATHER_LOCATION) else prefs[Keys.WEATHER_LOCATION] = encoded
        }
    }

    /** Sets the unit of the weather tile's temperatures. */
    suspend fun setTemperatureUnit(unit: TemperatureScale) {
        store.edit { it[Keys.TEMPERATURE_UNIT] = unit.name }
    }

    /** Sets whether the start screen shows the wallpaper or a solid color. */
    suspend fun setBackgroundMode(mode: BackgroundMode) {
        store.edit { it[Keys.BACKGROUND_MODE] = mode.name }
    }

    /** Sets how much the wallpaper behind the start screen is dimmed; kept within the allowed range. */
    suspend fun setWallpaperDimPercent(percent: Int) {
        store.edit { it[Keys.WALLPAPER_DIM_PERCENT] = decodeWallpaperDimPercent(percent) }
    }

    /** Sets how many medium tiles fit side by side on the start screen. */
    suspend fun setTilesPerRow(choice: TilesPerRow) {
        store.edit { it[Keys.TILES_PER_ROW] = choice.name }
    }

    /** Sets whether the start buttons sit beside the tiles, with two tiles per row. */
    suspend fun setButtonsBesideTiles(enabled: Boolean) {
        store.edit { it[Keys.BUTTONS_BESIDE_TILES] = enabled }
    }

    /** Sets the gap between tiles on the start screen. */
    suspend fun setTileSpacing(spacing: TileSpacing) {
        store.edit { it[Keys.TILE_SPACING] = spacing.name }
    }

    /** Turns expressive (springier, bouncier) motion on or off. */
    suspend fun setExpressiveMotion(enabled: Boolean) {
        store.edit { it[Keys.EXPRESSIVE_MOTION] = enabled }
    }

    /** Sets how bouncy expressive motion is. */
    suspend fun setMotionIntensity(intensity: MotionIntensity) {
        store.edit { it[Keys.EXPRESSIVE_MOTION_INTENSITY] = intensity.name }
    }

    /** Sets how long "Opening apps" holds a launch, put on the nearest fixed point ([openAppsDelayMillis]). */
    suspend fun setOpenAppsDelay(millis: Int) {
        store.edit { it[Keys.OPEN_APPS_DELAY] = openAppsDelayMillis(millis) }
    }

    /**
     * Turns one expressive [effect] on or off, in one transaction: an effect on by default is kept in the set
     * of turned-off effects, one off by default in the set of turned-on effects.
     */
    suspend fun setExpressiveEffect(effect: ExpressiveEffect, enabled: Boolean) {
        store.edit {
            if (effect.onByDefault) {
                val off = ExpressiveEffect.decodeAll(it[Keys.EXPRESSIVE_MOTION_OFF].orEmpty())
                it[Keys.EXPRESSIVE_MOTION_OFF] = ExpressiveEffect.encodeAll(if (enabled) off - effect else off + effect)
            } else {
                val on = ExpressiveEffect.decodeAll(it[Keys.EXPRESSIVE_MOTION_ON].orEmpty())
                it[Keys.EXPRESSIVE_MOTION_ON] = ExpressiveEffect.encodeAll(if (enabled) on + effect else on - effect)
            }
        }
    }

    /** Hides [key] from the app list, or shows it again; the set is edited in one transaction. */
    suspend fun setAppHidden(key: AppKey, hidden: Boolean) {
        val stored = HiddenApps.encode(key)
        store.edit {
            val current = it[Keys.HIDDEN_APPS].orEmpty()
            it[Keys.HIDDEN_APPS] = if (hidden) current + stored else current - stored
        }
    }

    /**
     * Names [key] [name] everywhere it is shown; a blank name, or the app's own [original] name, gives it
     * back its own. The names are edited in one transaction.
     */
    suspend fun setAppName(key: AppKey, name: String, original: String) {
        store.edit {
            val names = AppNames.withName(AppNames.decode(it[Keys.APP_NAMES]), key, name, original)
            if (names.isEmpty()) it.remove(Keys.APP_NAMES) else it[Keys.APP_NAMES] = AppNames.encode(names)
        }
    }

    /** Remembers that the first-run setup is over, so it is never shown again. */
    suspend fun setOnboardingCompleted() {
        store.edit { it[Keys.ONBOARDING_COMPLETED] = true }
    }

    /** Every stored setting as a backup entry, including ones this build does not know (see [toBackupSettings]). */
    suspend fun exportSettings(): List<BackupSetting> = store.data.first().toBackupSettings()

    /**
     * Replaces all settings with [entries] from a backup: everything is cleared first, so settings the
     * backup lacks fall back to their defaults. Onboarding stays done, since restoring is only possible
     * from inside a set-up launcher. Entries that can't be read are left out ([readable]). The theme is re-applied to the app at once.
     */
    suspend fun restoreSettings(entries: List<BackupSetting>) {
        store.edit { prefs ->
            prefs.clear()
            readable(entries).applyTo(prefs)
            prefs[Keys.ONBOARDING_COMPLETED] = true
        }
        applyStoredThemeMode()
    }

    internal companion object {
        /** The settings stored in [prefs], with the default for each one that is missing. */
        fun readSettings(prefs: Preferences): LauncherSettings {
            val defaults = LauncherSettings()
            return LauncherSettings(
                themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE], defaults.themeMode),
                useWallpaperColors = prefs[Keys.USE_WALLPAPER_COLORS] ?: defaults.useWallpaperColors,
                colorTheme = prefs[Keys.COLOR_THEME] ?: defaults.colorTheme,
                customColorThemes = CustomColorThemes.decode(prefs[Keys.CUSTOM_COLOR_THEMES]),
                tileColorMode = TileColorMode.fromStored(prefs[Keys.TILE_COLOR_MODE]),
                musicColors = prefs[Keys.MUSIC_COLORS] ?: defaults.musicColors,
                musicTileColors = prefs[Keys.MUSIC_TILE_COLORS] ?: defaults.musicTileColors,
                showTileLabels = prefs[Keys.SHOW_TILE_LABELS] ?: defaults.showTileLabels,
                showSettingsButton = prefs[Keys.SHOW_SETTINGS_BUTTON] ?: defaults.showSettingsButton,
                showSearchButton = prefs[Keys.SHOW_SEARCH_BUTTON] ?: defaults.showSearchButton,
                showAllAppsButton = prefs[Keys.SHOW_ALL_APPS_BUTTON] ?: defaults.showAllAppsButton,
                tileGaps = prefs[Keys.TILE_GAPS] ?: defaults.tileGaps,
                largeTileShortcuts = prefs[Keys.LARGE_TILE_SHORTCUTS] ?: defaults.largeTileShortcuts,
                themeTileShortcuts = prefs[Keys.THEME_TILE_SHORTCUTS] ?: defaults.themeTileShortcuts,
                themeAllAppIcons = prefs[Keys.THEME_ALL_APP_ICONS] ?: defaults.themeAllAppIcons,
                iconPack = IconPackInfo.decodeSelection(prefs[Keys.ICON_PACK]),
                appIcons = ChosenIcons.decode(prefs[Keys.APP_ICONS]),
                searchOnOpen = prefs[Keys.SEARCH_ON_OPEN] ?: defaults.searchOnOpen,
                appListBlur = prefs[Keys.APP_LIST_BLUR] ?: defaults.appListBlur,
                webSearch = prefs[Keys.WEB_SEARCH] ?: defaults.webSearch,
                letterSlider = prefs[Keys.LETTER_SLIDER] ?: defaults.letterSlider,
                badgeCorner = BadgeCorner.fromName(prefs[Keys.BADGE_CORNER], defaults.badgeCorner),
                notificationDisplay = NotificationDisplay.fromName(prefs[Keys.NOTIFICATION_DISPLAY], defaults.notificationDisplay),
                livePhotos = prefs[Keys.LIVE_PHOTOS] ?: defaults.livePhotos,
                photoSource = PhotoSource.decode(prefs[Keys.PHOTO_SOURCE]),
                liveMedia = prefs[Keys.LIVE_MEDIA] ?: defaults.liveMedia,
                liveWeather = prefs[Keys.LIVE_WEATHER] ?: defaults.liveWeather,
                weatherLocation = WeatherLocation.decode(prefs[Keys.WEATHER_LOCATION]),
                temperatureUnit = TemperatureScale.fromName(prefs[Keys.TEMPERATURE_UNIT], defaults.temperatureUnit),
                backgroundMode = BackgroundMode.fromName(prefs[Keys.BACKGROUND_MODE], defaults.backgroundMode),
                wallpaperDimPercent = decodeWallpaperDimPercent(prefs[Keys.WALLPAPER_DIM_PERCENT], defaults.wallpaperDimPercent),
                startBlur = prefs[Keys.START_BLUR] ?: defaults.startBlur,
                glassTiles = prefs[Keys.GLASS_TILES] ?: defaults.glassTiles,
                tilesPerRow = TilesPerRow.fromName(prefs[Keys.TILES_PER_ROW], defaults.tilesPerRow),
                buttonsBesideTiles = prefs[Keys.BUTTONS_BESIDE_TILES] ?: defaults.buttonsBesideTiles,
                tileSpacing = TileSpacing.fromName(prefs[Keys.TILE_SPACING], defaults.tileSpacing),
                expressiveMotion = ExpressiveMotion(
                    enabled = prefs[Keys.EXPRESSIVE_MOTION] ?: defaults.expressiveMotion.enabled,
                    intensity = MotionIntensity.fromName(prefs[Keys.EXPRESSIVE_MOTION_INTENSITY]),
                    turnedOff = ExpressiveEffect.decodeAll(prefs[Keys.EXPRESSIVE_MOTION_OFF].orEmpty()),
                    turnedOn = ExpressiveEffect.decodeAll(prefs[Keys.EXPRESSIVE_MOTION_ON].orEmpty()),
                    openAppsDelayMillis = openAppsDelayMillis(prefs[Keys.OPEN_APPS_DELAY]),
                ),
                closeAppsIntoTiles = prefs[Keys.CLOSE_APPS_INTO_TILES] ?: defaults.closeAppsIntoTiles,
                lockScreenCover = CoverScreens.fromName(prefs[Keys.LOCK_SCREEN_COVER]),
                lockScreenCoverHeight = (prefs[Keys.LOCK_SCREEN_COVER_HEIGHT] ?: defaults.lockScreenCoverHeight)
                    .coerceIn(PictureFit.COVER_HEIGHTS),
                hiddenApps = prefs[Keys.HIDDEN_APPS] ?: defaults.hiddenApps,
                appNames = AppNames.decode(prefs[Keys.APP_NAMES]),
                onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: defaults.onboardingCompleted,
                hideFolderNames = prefs[Keys.HIDE_FOLDER_NAMES] ?: defaults.hideFolderNames,
                blurStrengthPercent = (prefs[Keys.BLUR_STRENGTH] ?: defaults.blurStrengthPercent).coerceIn(BLUR_STRENGTH_RANGE),
                tileColorSource = TileColorSource.entries.firstOrNull { it.name == prefs[Keys.TILE_COLOR_SOURCE] }
                    ?: defaults.tileColorSource,
                customTileColors = prefs[Keys.CUSTOM_TILE_COLORS]?.split(',')?.mapNotNull { it.toIntOrNull() }
                    ?.take(MAX_CUSTOM_TILE_COLORS)?.takeIf { it.isNotEmpty() } ?: defaults.customTileColors,
                drawerFolders = decodeDrawerFolders(prefs[Keys.DRAWER_FOLDERS]),
                solidColors = prefs[Keys.SOLID_COLORS] ?: defaults.solidColors,
                listColorSource = TileColorSource.entries.firstOrNull { it.name == prefs[Keys.LIST_COLOR_SOURCE] }
                    ?: defaults.listColorSource,
                listColors = prefs[Keys.LIST_COLORS]?.split(',')?.mapNotNull { it.toIntOrNull() }
                    ?.take(MAX_CUSTOM_TILE_COLORS)?.takeIf { it.isNotEmpty() } ?: defaults.listColors,
                homeSearch = HomeSearch.fromName(
                    prefs[Keys.HOME_SEARCH],
                    oldSwitch = prefs[Keys.HOME_SEARCH_BAR] == true || prefs[Keys.APP_LIST_SEARCH_BOTTOM] == true,
                ),
                searchBarStyle = SearchBarStyle.entries.firstOrNull { it.name == prefs[Keys.SEARCH_BAR_STYLE] }
                    ?: defaults.searchBarStyle,
                searchBarColor = prefs[Keys.SEARCH_BAR_COLOR],
                searchButtonSizeDp = (prefs[Keys.SEARCH_BUTTON_SIZE] ?: defaults.searchButtonSizeDp).coerceIn(SEARCH_BUTTON_RANGE),
                senderPhotos = prefs[Keys.SENDER_PHOTOS] ?: defaults.senderPhotos,
                messageLists = prefs[Keys.MESSAGE_LISTS] ?: defaults.messageLists,
                notificationPictures = prefs[Keys.NOTIFICATION_PICTURES] ?: defaults.notificationPictures,
                mediaButtons = prefs[Keys.MEDIA_BUTTONS] ?: defaults.mediaButtons,
                liveCalendar = prefs[Keys.LIVE_CALENDAR] ?: defaults.liveCalendar,
                liveProgress = prefs[Keys.LIVE_PROGRESS] ?: defaults.liveProgress,
                peopleTiles = prefs[Keys.PEOPLE_TILES] ?: defaults.peopleTiles,
                deviceStats = prefs[Keys.DEVICE_STATS] ?: defaults.deviceStats,
                screenTime = prefs[Keys.SCREEN_TIME] ?: defaults.screenTime,
                topSpacingDp = (prefs[Keys.TOP_SPACING] ?: defaults.topSpacingDp).coerceIn(TOP_SPACING_RANGE),
                appDrawerGrid = prefs[Keys.APP_DRAWER_GRID] ?: defaults.appDrawerGrid,
                drawerColumns = (prefs[Keys.DRAWER_COLUMNS] ?: defaults.drawerColumns).coerceIn(DRAWER_COLUMNS_RANGE),
                drawerIconSizeDp = (prefs[Keys.DRAWER_ICON_SIZE] ?: defaults.drawerIconSizeDp).coerceIn(DRAWER_ICON_RANGE),
                drawerLabels = prefs[Keys.DRAWER_LABELS] ?: defaults.drawerLabels,
            )
        }

        /**
         * The [entries] whose value has the type their setting is read as, and those this build doesn't know. A
         * backup is a file anyone can edit: one switch stored as text would stop the home screen at every start.
         */
        fun readable(entries: List<BackupSetting>): List<BackupSetting> = entries.filter { entry ->
            try {
                readSettings(mutablePreferencesOf().also { listOf(entry).applyTo(it) })
                true
            } catch (_: ClassCastException) {
                false
            }
        }
    }

    /** DataStore keys. Their names are persisted, so never rename them. */
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_WALLPAPER_COLORS = booleanPreferencesKey("use_wallpaper_colors")
        val COLOR_THEME = stringPreferencesKey("color_theme")
        val CUSTOM_COLOR_THEMES = stringPreferencesKey("custom_color_themes")
        val TILE_COLOR_MODE = stringPreferencesKey("tile_color_mode")
        val MUSIC_COLORS = booleanPreferencesKey("music_colors")
        val MUSIC_TILE_COLORS = booleanPreferencesKey("music_tile_colors")
        val SHOW_TILE_LABELS = booleanPreferencesKey("show_tile_labels")
        val SHOW_SETTINGS_BUTTON = booleanPreferencesKey("show_settings_button")
        val SHOW_SEARCH_BUTTON = booleanPreferencesKey("show_search_button")
        val SHOW_ALL_APPS_BUTTON = booleanPreferencesKey("show_all_apps_button")
        val TILE_GAPS = booleanPreferencesKey("tile_gaps")
        val LARGE_TILE_SHORTCUTS = booleanPreferencesKey("large_tile_shortcuts")
        val THEME_TILE_SHORTCUTS = booleanPreferencesKey("theme_tile_shortcuts")
        val THEME_ALL_APP_ICONS = booleanPreferencesKey("theme_all_app_icons")
        val ICON_PACK = stringPreferencesKey("icon_pack")
        val APP_ICONS = stringPreferencesKey("app_icons")
        val SEARCH_ON_OPEN = booleanPreferencesKey("search_on_open")
        val APP_LIST_BLUR = booleanPreferencesKey("app_list_blur")
        val WEB_SEARCH = booleanPreferencesKey("web_search")
        val LETTER_SLIDER = booleanPreferencesKey("letter_slider")
        val BADGE_CORNER = stringPreferencesKey("badge_corner")
        val NOTIFICATION_DISPLAY = stringPreferencesKey("notification_display")
        val LIVE_PHOTOS = booleanPreferencesKey("live_photos")
        val PHOTO_SOURCE = stringPreferencesKey("photo_source")
        val LIVE_MEDIA = booleanPreferencesKey("live_media")
        val LIVE_WEATHER = booleanPreferencesKey("live_weather")
        val WEATHER_LOCATION = stringPreferencesKey("weather_location")
        val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
        val BACKGROUND_MODE = stringPreferencesKey("background_mode")
        val WALLPAPER_DIM_PERCENT = intPreferencesKey("wallpaper_dim_percent")
        val START_BLUR = booleanPreferencesKey("start_blur")
        val GLASS_TILES = booleanPreferencesKey("glass_tiles")
        val TILES_PER_ROW = stringPreferencesKey("tiles_per_row")
        val BUTTONS_BESIDE_TILES = booleanPreferencesKey("buttons_beside_tiles")
        val TILE_SPACING = stringPreferencesKey("tile_spacing")
        val EXPRESSIVE_MOTION = booleanPreferencesKey("expressive_motion")
        val EXPRESSIVE_MOTION_INTENSITY = stringPreferencesKey("expressive_motion_intensity")
        val EXPRESSIVE_MOTION_OFF = stringSetPreferencesKey("expressive_motion_off")
        val EXPRESSIVE_MOTION_ON = stringSetPreferencesKey("expressive_motion_on")
        val OPEN_APPS_DELAY = intPreferencesKey("open_apps_delay_ms")
        val CLOSE_APPS_INTO_TILES = booleanPreferencesKey("close_apps_into_tiles")
        val LOCK_SCREEN_COVER = stringPreferencesKey("lock_screen_cover_screens")
        val LOCK_SCREEN_COVER_HEIGHT = intPreferencesKey("lock_screen_cover_height")
        val HIDDEN_APPS = stringSetPreferencesKey("hidden_apps")
        val APP_NAMES = stringPreferencesKey("app_names")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val HIDE_FOLDER_NAMES = booleanPreferencesKey("hide_folder_names")
        val TOP_SPACING = intPreferencesKey("top_spacing")
        val SOLID_COLORS = booleanPreferencesKey("solid_colors")
        val LIST_COLOR_SOURCE = stringPreferencesKey("list_color_source")
        val LIST_COLORS = stringPreferencesKey("list_colors")
        val APP_LIST_SEARCH_BOTTOM = booleanPreferencesKey("app_list_search_bottom")
        val HOME_SEARCH = stringPreferencesKey("home_search")
        val HOME_SEARCH_BAR = booleanPreferencesKey("home_search_bar")
        val SEARCH_BAR_STYLE = stringPreferencesKey("search_bar_style")
        val SEARCH_BAR_COLOR = intPreferencesKey("search_bar_color")
        val SEARCH_BUTTON_SIZE = intPreferencesKey("search_button_size")
        val SENDER_PHOTOS = booleanPreferencesKey("sender_photos")
        val MESSAGE_LISTS = booleanPreferencesKey("message_lists")
        val NOTIFICATION_PICTURES = booleanPreferencesKey("notification_pictures")
        val MEDIA_BUTTONS = booleanPreferencesKey("media_buttons")
        val LIVE_CALENDAR = booleanPreferencesKey("live_calendar")
        val LIVE_PROGRESS = booleanPreferencesKey("live_progress")
        val PEOPLE_TILES = booleanPreferencesKey("people_tiles")
        val DEVICE_STATS = booleanPreferencesKey("device_stats")
        val SCREEN_TIME = booleanPreferencesKey("screen_time")
        val TILE_COLOR_SOURCE = stringPreferencesKey("tile_color_source")
        val CUSTOM_TILE_COLORS = stringPreferencesKey("custom_tile_colors")
        val DRAWER_FOLDERS = stringPreferencesKey("drawer_folders")
        val BLUR_STRENGTH = intPreferencesKey("blur_strength")
        val APP_DRAWER_GRID = booleanPreferencesKey("app_drawer_grid")
        val DRAWER_COLUMNS = intPreferencesKey("drawer_columns")
        val DRAWER_ICON_SIZE = intPreferencesKey("drawer_icon_size")
        val DRAWER_LABELS = booleanPreferencesKey("drawer_labels")
    }
}
