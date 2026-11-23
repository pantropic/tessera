// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import me.ax4w.tessera.R
import me.ax4w.tessera.settings.SettingsTarget

/**
 * Glyph and name of one of Tessera's own tile kinds, shared by the start screen (placeholder
 * face) and the app list (where these tiles can be pinned).
 *
 * @property kind the tile kind described.
 * @property icon the kind's glyph.
 * @property label the kind's name, also its accessibility label.
 * @property settings the part of the settings this tile is configured in, if it has one; the app
 *   list then offers a button for it next to pinning.
 * @property repeatable whether the tile can be pinned any number of times (widget slots): the app
 *   list then always offers "Add to start" and never "Unpin".
 */
data class OwnTileInfo(
    val kind: TileKind,
    @param:DrawableRes val icon: Int,
    @param:StringRes val label: Int,
    val settings: OwnTileSettings? = null,
    val repeatable: Boolean = false,
)

/**
 * A button that opens part of the settings, shown on an own tile's card in the app list.
 *
 * @property label the button's text.
 * @property target the settings section it opens.
 */
data class OwnTileSettings(@param:StringRes val label: Int, val target: SettingsTarget)

/** Glyph and name of this kind if it is one of Tessera's own tiles; null for app tiles, shortcuts and folders. */
fun TileKind.ownTileInfo(): OwnTileInfo? = when (this) {
    is TileKind.App, is TileKind.Shortcut, is TileKind.Folder -> null
    TileKind.Weather -> OwnTileInfo(
        kind = this,
        icon = R.drawable.ic_tile_weather,
        label = R.string.start_tile_weather,
        settings = OwnTileSettings(R.string.weather_settings_button, SettingsTarget.Weather),
    )
    is TileKind.Widget -> OwnTileInfo(
        kind = this,
        icon = R.drawable.ic_tile_widget,
        label = R.string.start_tile_widget,
        repeatable = true,
    )
}

/**
 * Every one of Tessera's own tile kinds, in the order the app list offers them. A new kind gets an
 * entry here as well as in [ownTileInfo]. The widget entry is a template: pinning it creates a slot
 * with its own id (see [TileRepository.pinWidgetSlot]).
 */
val OWN_TILES: List<OwnTileInfo> = listOf(TileKind.Weather, TileKind.Widget(slotId = "")).mapNotNull { it.ownTileInfo() }
