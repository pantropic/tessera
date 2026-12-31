// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.LaunchKey
import me.ax4w.tessera.apps.ShortcutKey

/** Default number of unit columns on the start screen. A medium tile spans two, so three fit per row. */
const val START_GRID_COLUMNS = 6

/**
 * Tile footprint on the start grid, in grid units.
 *
 * @property columns horizontal span on the default grid.
 * @property rows vertical span.
 * @property widgetOnly whether only widget slots may use the size. App tiles and Tessera's own
 *   tiles never get it, and it is not part of their resize cycle.
 */
@Serializable
enum class TileSize(val columns: Int, val rows: Int, val widgetOnly: Boolean = false) {
    Small(1, 1),
    Medium(2, 2),
    Wide(4, 2),
    Large(4, 4),

    /** A whole row, two units tall: search bars, agendas and other widgets that want the full width. */
    FullWidth(START_GRID_COLUMNS, 2, widgetOnly = true),

    /** A whole row, three units tall. */
    FullWidthTall(START_GRID_COLUMNS, 3, widgetOnly = true),
    ;

    /** Full-width widgets follow the grid while other sizes keep their unit spans. */
    fun columnsFor(gridColumns: Int): Int = when (this) {
        FullWidth, FullWidthTall -> gridColumns
        else -> columns.coerceAtMost(gridColumns)
    }

    /**
     * The next size in the resize cycle of app tiles and own tiles (small → medium → wide → large →
     * small). Widget-only sizes are skipped; a tile that somehow has one restarts at medium.
     */
    fun next(): TileSize {
        val cycle = entries.filterNot { it.widgetOnly }
        val index = cycle.indexOf(this)
        return if (index < 0) Medium else cycle[(index + 1) % cycle.size]
    }
}

/** The tallest a freely sized tile can be, in grid rows. */
const val MAX_SPAN_ROWS = 8

/** A footprint the user chose freely, in grid units, in place of one of the standard [TileSize]s. */
@Serializable
data class TileSpan(val columns: Int, val rows: Int) {
    /** The standard size whose content layout fits this footprint best. */
    fun contentSize(): TileSize = when {
        columns <= 1 || rows <= 1 -> TileSize.Small
        columns >= TileSize.Large.columns && rows >= TileSize.Large.rows -> TileSize.Large
        columns >= TileSize.Wide.columns -> TileSize.Wide
        else -> TileSize.Medium
    }
}

/**
 * Identity of an installed widget provider, safe to persist: the receiver component plus the
 * profile it is installed in (the same two parts an app key has).
 *
 * @property packageName the provider's package.
 * @property className the provider's `AppWidgetProvider` receiver class.
 * @property userSerial serial number of the user profile, from `UserManager.getSerialNumberForUser`.
 */
@Serializable
data class WidgetProvider(
    val packageName: String,
    val className: String,
    val userSerial: Long,
)

/**
 * Where a folder child came from when it was a tile on the start grid, so removing it from the folder
 * can put the tile back as it was. Absent for apps added straight from the app list.
 *
 * @property index the tile's position in the tile list when it moved into the folder; clamped to
 *   the list when it comes back.
 * @property size the tile's size on the grid (children themselves are only small or medium).
 * @property shape the tile's shape choice, see [Tile.shape].
 * @property span the tile's freely chosen footprint, see [Tile.span].
 */
@Serializable
data class GridOrigin(
    val index: Int,
    val size: TileSize = TileSize.Medium,
    val shape: TileShape? = null,
    val span: TileSpan? = null,
)

/**
 * One app or pinned shortcut inside a folder. A web app is often only a shortcut its browser pinned, but
 * an app to the user, so folders call all their children apps. A child is rendered as a small tile in the
 * open folder's panel, so it keeps the few tile settings an app tile has.
 *
 * @property kind the app or shortcut, as the tile it would be on the grid.
 * @property size [TileSize.Small] or [TileSize.Medium]; folders never hold bigger tiles.
 * @property photoSlideshow the app tile's photo slideshow choice, kept so a pinned tile loses
 *   nothing when it moves into a folder and back (see [Tile.photoSlideshow]).
 * @property origin the grid tile the child was before it moved in, or null if it was never pinned
 *   (old saved folders have none and behave like that).
 * @property clockFace the app tile's clock face choice, kept like [photoSlideshow] (see [Tile.clockFace]).
 * @property color the tile's own color, kept likewise (see [Tile.color]).
 */
@Serializable(with = FolderAppSerializer::class)
data class FolderApp(
    val kind: FolderableKind,
    val size: TileSize = TileSize.Medium,
    val photoSlideshow: Boolean? = null,
    val origin: GridOrigin? = null,
    val clockFace: Boolean? = null,
    val color: TileColorChoice? = null,
) {
    /** The child for [app], with an app's defaults. */
    constructor(app: AppKey) : this(TileKind.App(app))

    /** The app, or null for a pinned shortcut. */
    val app: AppKey? get() = (kind as? TileKind.App)?.app

    /** The pinned shortcut, or null for an app. */
    val shortcut: TileKind.Shortcut? get() = kind as? TileKind.Shortcut
}

/**
 * What a tile shows and what tapping it does.
 *
 * App tiles open their app, shortcut tiles their pinned shortcut and folders open inline; the other
 * kinds are Tessera's own live tiles and widget slots. New kinds must get a
 * stable [SerialName] because the name is written to disk. Removed kinds (`"music"`, `"clock"`,
 * `"photos"`) are skipped when an old layout is loaded; never reuse their names.
 */
@Serializable
sealed interface TileKind {

    /** A pinned app. Its live content comes from the app's notifications. */
    @Serializable
    @SerialName("app")
    data class App(val app: AppKey) : FolderableKind

    /**
     * A shortcut another app asked the launcher to pin (Chrome's "Add to home screen"). It opens
     * through the launcher shortcut API and has no live faces.
     *
     * @property shortcut which shortcut it is.
     * @property label the shortcut's name when it was pinned; shown only until the current one can
     *   be read, and kept as the fallback if the shortcut's app does not answer.
     */
    @Serializable
    @SerialName("shortcut")
    data class Shortcut(val shortcut: ShortcutKey, val label: String) : FolderableKind

    /** Current conditions and forecast from Open-Meteo. */
    @Serializable
    @SerialName("weather")
    data object Weather : TileKind

    /**
     * A widget slot: an Android app widget on the start grid, or an empty slot waiting for one.
     * Slots can be pinned any number of times, so each has its own [slotId].
     *
     * @property slotId stable identity of the slot, unique among slots; it is the owning tile's id
     *   at creation. The template kind in the app list uses an empty one.
     * @property appWidgetId the id the widget host allocated for the widget, or null while the slot
     *   is empty.
     * @property provider which widget fills the slot; null exactly when the slot is empty.
     */
    @Serializable
    @SerialName("widget")
    data class Widget(
        val slotId: String,
        val appWidgetId: Int? = null,
        val provider: WidgetProvider? = null,
    ) : TileKind {

        /** Whether no widget has been chosen for the slot yet. */
        val isEmpty: Boolean get() = appWidgetId == null
    }

    /**
     * A folder of apps and pinned shortcuts: a normal tile whose face is a mini grid of their icons and which opens
     * inline, as a panel below its row. Folders never nest and hold no Tessera tiles.
     *
     * @property folderId stable identity of the folder; it is the owning tile's id at creation.
     * @property name what the user called the folder; never blank (see [sanitizeFolderName]).
     * @property apps the children in display order, without duplicates.
     */
    @Serializable
    @SerialName("folder")
    data class Folder(
        val folderId: String,
        val name: String,
        val apps: List<FolderApp> = emptyList(),
    ) : TileKind
}

/** The tile kinds that can also live inside a folder, as a [FolderApp]. */
@Serializable
sealed interface FolderableKind : TileKind

/**
 * One tile on the start screen.
 *
 * Tiles are stored as an ordered list. The grid without gaps packs them in that order ([packTiles]);
 * with "Keep tiles where you drop them" on, saved cells place them instead ([placeStartTiles]).
 *
 * @property id unique, stable identifier; also seeds the tile's color role.
 * @property kind what the tile shows.
 * @property size footprint on the grid.
 * @property shape the tile's shape: picked at random when it was added ([randomShape]) or by the user,
 *   or null for the default of its kind and size (starter tiles, layouts from before random shapes).
 *   Read it through [effectiveShape], which also handles shapes that do not fit the current size.
 * @property photoSlideshow whether an app tile shows a photo slideshow: the user's choice, or null
 *   for automatic (on for the default gallery app, off for other apps). Ignored by other kinds and
 *   overridden by the global "Photo slideshow" setting.
 * @property showShortcuts whether a large app tile shows its app's shortcut buttons at all (the user can
 *   switch them off per tile, under the global "Shortcuts on large tiles" setting).
 * @property hiddenShortcuts ids of the app's shortcuts the user took off the tile's buttons ("Choose
 *   shortcuts"); every other shortcut shows, so ones the app adds later appear on their own.
 * @property clockFace whether a clock app's tile shows the time in place of its icon: the user's choice,
 *   or null for automatic (on for the default clock app, off for other clock apps). Ignored by other
 *   apps and kinds.
 * @property startCell the tile's top-start cell on the grid with gaps, or null until a move there saved
 *   one; the packed grid ignores it.
 * @property color the color the user gave this tile, or null to follow the color settings. Widgets have none.
 */
@Serializable
data class Tile(
    val id: String,
    val kind: TileKind,
    val size: TileSize = TileSize.Medium,
    val shape: TileShape? = null,
    val photoSlideshow: Boolean? = null,
    val showShortcuts: Boolean = true,
    val hiddenShortcuts: Set<String> = emptySet(),
    val clockFace: Boolean? = null,
    val startCell: TileCell? = null,
    val span: TileSpan? = null,
    val color: TileColorChoice? = null,
) {
    /** How many columns the tile covers on a grid of [gridColumns]. */
    fun columnsFor(gridColumns: Int): Int = span?.columns?.coerceIn(1, gridColumns) ?: size.columnsFor(gridColumns)

    /** How many rows the tile covers. */
    val rows: Int get() = span?.rows?.coerceIn(1, MAX_SPAN_ROWS) ?: size.rows

    /** Whether the footprint is 1:1. */
    val isSquare: Boolean get() = span?.let { it.columns == it.rows } ?: (size.columns == size.rows)

    /** Width divided by height. */
    val aspectRatio: Float get() = span?.let { it.columns.toFloat() / it.rows } ?: (size.columns.toFloat() / size.rows)
}

/**
 * The persisted start screen.
 *
 * @property tiles tiles in display order; on the grid with gaps, their saved cells place them.
 * @property seeded true once the default starter layout has been created; stays true even if
 *   the user later unpins everything, so the defaults are never re-added.
 * @property gridVersion how [tiles] are ordered for packing; files without it come from before the
 *   1×1 grid and are reordered once ([TileRepository.migrateToOneByOneGrid]).
 */
@Serializable
data class TileLayout(
    val tiles: List<Tile> = emptyList(),
    val seeded: Boolean = false,
    val gridVersion: Int = ONE_BY_ONE_GRID_VERSION,
)

/** The app or shortcut a tile of this kind opens; null for folders and Tessera's own tiles, which stand for no single app. */
val TileKind.launchKey: LaunchKey?
    get() = when (this) {
        is TileKind.App -> app
        is TileKind.Shortcut -> shortcut
        else -> null
    }
