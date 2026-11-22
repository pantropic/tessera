// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.StringRes
import me.ax4w.tessera.R
import me.ax4w.tessera.weather.WeatherState

/**
 * A call to action a tile shows in place of its name because it cannot show anything useful yet.
 * Tapping a tile with a prompt opens the settings where the missing piece can be set, or, for
 * [ShowPhotos], asks for the permission right there; [ChooseWidget] only hints at the picker.
 *
 * @property label the text shown on the tile.
 */
enum class TilePrompt(@param:StringRes val label: Int) {
    /** The weather tile has no location. */
    SetLocation(R.string.weather_prompt_set_location),

    /** The weather tile wants the device's location but lacks the permission. */
    AllowLocation(R.string.weather_prompt_allow_location),

    /** A gallery tile would show photos but lacks the photo permission; tapping asks for it. */
    ShowPhotos(R.string.photos_prompt_show),

    /** A widget slot has no widget yet; holding it (edit mode) offers the picker, tapping does nothing. */
    ChooseWidget(R.string.widget_slot_hint),
}

/** The prompt a weather tile in this state shows, or null if it needs none. */
internal fun WeatherState.prompt(): TilePrompt? = when (this) {
    WeatherState.NoLocation -> TilePrompt.SetLocation
    WeatherState.NeedsPermission -> TilePrompt.AllowLocation
    else -> null
}
