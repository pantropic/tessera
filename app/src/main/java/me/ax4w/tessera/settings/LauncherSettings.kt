// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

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
 * @property showTileLabels whether tiles show their name. Screen readers announce tiles either way.
 * @property themeAllAppIcons whether apps without a themed icon get a generated matching one
 *   instead of their colored icon.
 * @property notificationDisplay what app tiles show of their notifications: previews, only a count,
 *   or nothing. Needs notification access.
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
 * @property onboardingCompleted whether the first-run setup was finished (or skipped because the
 *   start screen already existed).
 */
data class LauncherSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val showTileLabels: Boolean = true,
    val themeAllAppIcons: Boolean = true,
    val notificationDisplay: NotificationDisplay = NotificationDisplay.Previews,
    val livePhotos: Boolean = true,
    val photoSource: PhotoSource = PhotoSource.Recent,
    val liveMedia: Boolean = true,
    val liveWeather: Boolean = true,
    val weatherLocation: WeatherLocation? = null,
    val temperatureUnit: TemperatureScale = TemperatureScale.Celsius,
    val onboardingCompleted: Boolean = false,
)
