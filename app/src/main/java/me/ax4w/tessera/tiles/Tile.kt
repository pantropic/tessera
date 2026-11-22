// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import me.ax4w.tessera.apps.AppKey

/** Number of unit columns on the start screen. A medium tile spans two, so three fit per row. */
const val START_GRID_COLUMNS = 6

/**
 * Tile footprint on the start grid, in grid units.
 *
 * @property columns horizontal span.
 * @property rows vertical span.
 */
@Serializable
enum class TileSize(val columns: Int, val rows: Int) {
    Small(1, 1),
    Medium(2, 2),
    Wide(4, 2),
    Large(4, 4);

    /** The next size in the resize cycle (small → medium → wide → large → small). */
    fun next(): TileSize = entries[(ordinal + 1) % entries.size]
}

/**
 * What a tile shows and what tapping it does.
 *
 * App tiles open their app; the other kinds are Tessera's own live tiles. New kinds must get a
 * stable [SerialName] because the name is written to disk. Removed kinds (`"music"`, `"clock"`,
 * `"photos"`) are skipped when an old layout is loaded; never reuse their names.
 */
@Serializable
sealed interface TileKind {

    /** A pinned app. Its live content comes from the app's notifications. */
    @Serializable
    @SerialName("app")
    data class App(val app: AppKey) : TileKind

    /** Current conditions and forecast from Open-Meteo. */
    @Serializable
    @SerialName("weather")
    data object Weather : TileKind
}

/**
 * One tile on the start screen.
 *
 * Tiles are stored as an ordered list; their grid position is derived from that order by the
 * packing algorithm, never stored.
 *
 * @property id unique, stable identifier; also seeds the tile's color role.
 * @property kind what the tile shows.
 * @property size footprint on the grid.
 * @property shape the shape the user picked, or null for the default of its kind and size. Read it
 *   through [effectiveShape], which also handles shapes that do not fit the current size.
 * @property photoSlideshow whether an app tile shows a photo slideshow: the user's choice, or null
 *   for automatic (on for the default gallery app, off for other apps). Ignored by other kinds and
 *   overridden by the global "Photo slideshow" setting.
 */
@Serializable
data class Tile(
    val id: String,
    val kind: TileKind,
    val size: TileSize = TileSize.Medium,
    val shape: TileShape? = null,
    val photoSlideshow: Boolean? = null,
)

/**
 * The persisted start screen.
 *
 * @property tiles tiles in display order.
 * @property seeded true once the default starter layout has been created; stays true even if
 *   the user later unpins everything, so the defaults are never re-added.
 */
@Serializable
data class TileLayout(
    val tiles: List<Tile> = emptyList(),
    val seeded: Boolean = false,
)
