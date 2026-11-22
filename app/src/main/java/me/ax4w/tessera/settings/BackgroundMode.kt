// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/** Largest wallpaper dimming the settings offer, in percent. More would hide the wallpaper for little gain. */
const val MAX_WALLPAPER_DIM_PERCENT = 60

/** Dimming above this (percent) turns a light wallpaper dark enough for light status bar icons. */
private const val LIGHT_ICON_DIM_PERCENT = 25

/**
 * What is behind the start screen's tiles (the app list always has its own surface).
 *
 * Stored by [name]; the names are persisted, so never rename them.
 */
enum class BackgroundMode {
    /** The system wallpaper, optionally dimmed by [LauncherSettings.wallpaperDimPercent]. */
    Wallpaper,

    /** A flat surface color of the theme; the wallpaper is hidden. */
    SolidColor,
    ;

    companion object {
        /** The mode stored as [name], or [default] if [name] is null or unknown. */
        fun fromName(name: String?, default: BackgroundMode = Wallpaper): BackgroundMode =
            entries.firstOrNull { it.name == name } ?: default
    }
}

/** A stored dim percentage kept to the range the settings allow; [default] if none is stored. */
fun decodeWallpaperDimPercent(stored: Int?, default: Int = 0): Int =
    (stored ?: default).coerceIn(0, MAX_WALLPAPER_DIM_PERCENT)

/** Opacity (0 to 1) of the black scrim that dims the wallpaper by [percent]. */
fun wallpaperDimAlpha(percent: Int): Float = percent.coerceIn(0, MAX_WALLPAPER_DIM_PERCENT) / 100f

/**
 * Whether the status and navigation bar icons over the start screen should be dark.
 *
 * Over a solid background they follow the theme, like on the app list. Over the wallpaper they
 * follow the wallpaper's own hint, unless it is dimmed so far that it is no longer light.
 *
 * @param mode the background setting.
 * @param wallpaperSupportsDarkText the wallpaper's own hint that dark icons read well on it.
 * @param dimPercent the wallpaper dimming.
 * @param darkTheme whether Tessera is in its dark theme.
 */
fun startScreenUsesDarkIcons(
    mode: BackgroundMode,
    wallpaperSupportsDarkText: Boolean,
    dimPercent: Int,
    darkTheme: Boolean,
): Boolean = when (mode) {
    BackgroundMode.SolidColor -> !darkTheme
    BackgroundMode.Wallpaper -> wallpaperSupportsDarkText && dimPercent <= LIGHT_ICON_DIM_PERCENT
}
