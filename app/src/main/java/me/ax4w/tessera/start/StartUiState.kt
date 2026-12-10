// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.runtime.Immutable
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.HandlerInfo
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.clock.tileClockChoice
import me.ax4w.tessera.photos.PhotoTileState
import me.ax4w.tessera.photos.tileSlideshowChoice
import me.ax4w.tessera.settings.BackgroundMode
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.settings.TileSpacing
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileColorRole
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TilePane
import me.ax4w.tessera.tiles.TilePlacement
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.assignColorRoles
import me.ax4w.tessera.tiles.effectiveShape
import me.ax4w.tessera.tiles.folderChildTiles
import me.ax4w.tessera.tiles.isShortcutVisible
import me.ax4w.tessera.tiles.packTiles
import me.ax4w.tessera.tiles.rowCount
import me.ax4w.tessera.tiles.withTileMoved
import me.ax4w.tessera.weather.WeatherState
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WIDGET_SIZES
import me.ax4w.tessera.widgets.WidgetFacts
import me.ax4w.tessera.widgets.allowedWidgetSizes

/**
 * One tile as the start screen draws it.
 *
 * @property placement the tile and its grid position.
 * @property colorRole which tonal palette the tile uses.
 * @property appLabel the app's name for app tiles and the current label of a pinned shortcut, or
 *   null for Tessera's own tiles and while the app list is still loading.
 * @property prompt what the tile asks the user to do instead of showing its name, or null.
 * @property slideshowChoice for an app tile that can show photos, whether its photo slideshow is
 *   switched on (the edit-mode switch's state); null if the tile has no such switch.
 * @property clockChoice for a clock app's tile, whether it shows the time (the edit-mode switch's state);
 *   null if the tile has no such switch.
 * @property allowedSizes for a widget slot, the sizes its widget allows (all of them while the slot
 *   is empty), smallest first; null for tiles that use the normal size cycle.
 * @property widgetLabel the name of the widget in a filled slot, while its provider is known.
 * @property parentFolderId for an app shown in an open folder's panel, the folder tile's id; null
 *   for tiles on the grid.
 * @property isOpen whether this is a folder whose panel is open.
 */
@Immutable
data class StartTileUi(
    val placement: TilePlacement,
    val colorRole: TileColorRole,
    val appLabel: String?,
    val prompt: TilePrompt? = null,
    val slideshowChoice: Boolean? = null,
    val clockChoice: Boolean? = null,
    val allowedSizes: List<TileSize>? = null,
    val widgetLabel: String? = null,
    val parentFolderId: String? = null,
    val isOpen: Boolean = false,
) {
    /** The underlying tile. */
    val tile: Tile get() = placement.tile

    /** The shape the tile is drawn with (see [effectiveShape]). */
    val shape: TileShape get() = effectiveShape(placement.tile)

    /** The folder this tile is, or null for other tiles. */
    val folder: TileKind.Folder? get() = placement.tile.kind as? TileKind.Folder

    /** The widget slot this tile is, or null for other tiles. */
    val widgetSlot: TileKind.Widget? get() = placement.tile.kind as? TileKind.Widget

    /** Whether the Resize button has anything to offer: widgets with a single allowed size cannot be resized. */
    val canResize: Boolean get() = allowedSizes == null || allowedSizes.size > 1
}

/**
 * The open folder's panel as the start screen draws it.
 *
 * @property tileId the folder tile the panel belongs to.
 * @property name the folder's name, shown above the apps.
 * @property children the folder's apps, packed into the panel's own mini grid (same columns as the
 *   start grid, so they line up with the tiles above and below).
 * @property rowCount rows used by [children].
 */
@Immutable
data class OpenFolderUi(
    val tileId: String,
    val name: String,
    val children: List<StartTileUi>,
    val rowCount: Int,
)

/**
 * Everything the start screen renders.
 *
 * @property tiles visible tiles of the [TilePane.Main] grid in display order, already packed (in
 *   preview order while dragging).
 * @property rowCount rows used by the packed main grid.
 * @property extraTiles the same for the [TilePane.Extra] grid, shown only on an unfolded screen.
 * @property extraRowCount rows used by the packed extra grid.
 * @property openFolder the folder whose panel is open, or null.
 * @property selectedTileId the tile being edited (a grid tile or an app in the open panel);
 *   non-null exactly while in edit mode.
 * @property isDragging whether the selected tile is currently being dragged.
 * @property incoming the tile being dragged in from the app list beside the grid (see
 *   [EditState.incoming]), also while it is not over the grid; null otherwise.
 * @property isPickingShape whether the shape picker is open for the selected tile.
 * @property isPickingWidget whether the widget picker is open for the selected widget slot.
 * @property grid the grid's cell size in dp; the picker derives each widget's default size from it.
 * @property showTileLabels whether tiles show their names (a user setting).
 * @property showSettingsButton whether the round settings button shows below the tiles (a user setting).
 * @property showAllAppsButton whether the "All apps" button shows below the tiles (a user setting).
 * @property largeTileShortcuts whether large app tiles show their app's shortcuts (a user setting).
 * @property themeTileShortcuts whether those shortcut buttons' icons follow the icon theme (a user setting).
 * @property tileSpacing the gap between tiles (a user setting).
 * @property closeAppsIntoTiles whether apps swiped away land on their tiles (an experimental user setting).
 * @property backgroundMode what is drawn behind the tiles (a user setting).
 * @property wallpaperDimPercent how much the wallpaper is darkened behind the tiles (a user setting).
 * @property glassTiles whether grid tiles and an open folder's panel are see-through over the wallpaper
 *   (the "Glass tiles" setting). Only over the wallpaper: on a solid background they would merely
 *   look paler.
 */
@Immutable
data class StartUiState(
    val tiles: List<StartTileUi> = emptyList(),
    val rowCount: Int = 0,
    val extraTiles: List<StartTileUi> = emptyList(),
    val extraRowCount: Int = 0,
    val openFolder: OpenFolderUi? = null,
    val selectedTileId: String? = null,
    val isDragging: Boolean = false,
    val incoming: Tile? = null,
    val isPickingShape: Boolean = false,
    val isPickingWidget: Boolean = false,
    val grid: GridDp = GridDp.Typical,
    val showTileLabels: Boolean = true,
    val showSettingsButton: Boolean = true,
    val showAllAppsButton: Boolean = true,
    val largeTileShortcuts: Boolean = true,
    val themeTileShortcuts: Boolean = true,
    val tileSpacing: TileSpacing = TileSpacing.Normal,
    val closeAppsIntoTiles: Boolean = false,
    val backgroundMode: BackgroundMode = BackgroundMode.Wallpaper,
    val wallpaperDimPercent: Int = 0,
    val glassTiles: Boolean = false,
) {
    /** Whether the grid is in edit mode. */
    val inEditMode: Boolean get() = selectedTileId != null

    /** The packed tiles of [pane]'s grid. */
    fun tilesOf(pane: TilePane): List<StartTileUi> = if (pane == TilePane.Main) tiles else extraTiles

    /** Rows used by [pane]'s grid. */
    fun rowCountOf(pane: TilePane): Int = if (pane == TilePane.Main) rowCount else extraRowCount

    /**
     * Whether [tile] is drawn as glass. Only grid tiles are: an open folder's panel is the glass
     * there, and its apps sit on it as solid tiles (glass on glass would only shift their colors).
     */
    fun isGlass(tile: StartTileUi): Boolean = glassTiles && tile.parentFolderId == null

    /** The tile being edited, or null outside edit mode. */
    val selectedTile: StartTileUi? get() = selectedTileId?.let(::tileOf)

    /** The tile [id] on either grid or in the open folder's panel, or null if none shows it. */
    fun tileOf(id: String): StartTileUi? =
        tiles.firstOrNull { it.tile.id == id } ?: extraTiles.firstOrNull { it.tile.id == id }
            ?: openFolder?.children?.firstOrNull { it.tile.id == id }
}

/**
 * The view model's private edit-mode state.
 *
 * @property selectedTileId the selected tile, or null outside edit mode.
 * @property dragTargetIndex while dragging, the index among the visible tiles of [dragTargetPane]
 *   (or of its folder, for an app in an open panel) where the selected tile would land; null when
 *   not dragging.
 * @property dragTargetPane while dragging a grid tile, the grid it would land on; null for the
 *   tile's own grid.
 * @property incoming a tile dragged in from the app list beside the grid (an unfolded screen): the
 *   app's or Weather's grid tile if it has one, else a new tile that joins the layout only when
 *   dropped. It is [selectedTileId] meanwhile, and [dragTargetIndex] is null while it is not over
 *   the grid.
 * @property pickingShape whether the shape picker is open for the selected tile.
 * @property pickingWidget whether the widget picker is open for the selected widget slot.
 */
internal data class EditState(
    val selectedTileId: String? = null,
    val dragTargetIndex: Int? = null,
    val dragTargetPane: TilePane? = null,
    val incoming: Tile? = null,
    val pickingShape: Boolean = false,
    val pickingWidget: Boolean = false,
)

/**
 * Tiles that should be shown: everything except app tiles whose app is not installed and shortcut
 * tiles that are not in [shortcuts] (removed, disabled, their app gone). Folders lose
 * their uninstalled apps the same way, and disappear if none is left. While [appLabels] is empty
 * (the app list has not loaded yet) every app tile counts as visible, and while [shortcuts] is null
 * every shortcut tile does, so tiles don't flash away during startup. Hidden tiles and apps stay in
 * storage and return if the app or shortcut does.
 */
internal fun visibleTiles(
    stored: List<Tile>,
    appLabels: Map<AppKey, String>,
    shortcuts: Map<ShortcutKey, String>? = null,
): List<Tile> =
    if (appLabels.isEmpty() && shortcuts == null) {
        stored
    } else {
        stored.mapNotNull { tile ->
            when (val kind = tile.kind) {
                is TileKind.App -> tile.takeIf { appLabels.isEmpty() || kind.app in appLabels }
                is TileKind.Shortcut -> tile.takeIf { isShortcutVisible(kind.shortcut, shortcuts) }
                is TileKind.Folder -> {
                    val installed = kind.apps.filter { appLabels.isEmpty() || it.app in appLabels }
                    tile.copy(kind = kind.copy(apps = installed)).takeIf { installed.isNotEmpty() || kind.apps.isEmpty() }
                }
                else -> tile
            }
        }
    }

/**
 * Derives the [StartUiState] from the stored tiles, the installed apps, the edit state and the
 * launcher [settings]; the weather tile prompts according to [weather] and gallery tiles according
 * to [photos]. [widgets] describes the widget in a filled slot (null if its provider is gone) and
 * [grid] turns tile sizes into the dp a widget gets, which decides the sizes it allows.
 * [openFolderId] names the folder tile whose panel is open; if it is not a visible folder, none is.
 * [shortcuts] holds the launchable pinned shortcuts and their current labels (null while unknown).
 * [clockApps] are the clock apps, whose tiles can show the time.
 *
 * Each [TilePane] is packed on its own. Positions follow the drag preview, in which a dragged grid
 * tile may already sit on the other grid ([EditState.dragTargetPane]); color roles follow the
 * committed order so tiles keep their colors while others reflow around a drag. An app in the open
 * folder's panel can be the selected and the dragged tile too; it reorders within the panel only.
 * A tile dragged in from the app list ([EditState.incoming]) joins the preview while it is over a
 * grid; a new one borrows a color until it is dropped.
 */
internal fun buildStartUiState(
    stored: List<Tile>,
    appLabels: Map<AppKey, String>,
    edit: EditState,
    settings: LauncherSettings = LauncherSettings(),
    weather: WeatherState = WeatherState.Loading,
    photos: PhotoTileState = PhotoTileState(),
    grid: GridDp = GridDp.Typical,
    widgets: (TileKind.Widget) -> WidgetFacts? = { null },
    columns: Int = START_GRID_COLUMNS,
    openFolderId: String? = null,
    shortcuts: Map<ShortcutKey, String>? = null,
    clockApps: HandlerInfo = HandlerInfo(),
): StartUiState {
    val visible = visibleTiles(stored, appLabels, shortcuts)
    val openFolderTile = visible.firstOrNull { it.id == openFolderId && it.kind is TileKind.Folder }
    val childTiles = openFolderTile?.folderChildTiles().orEmpty()
    val incoming = edit.incoming?.takeIf { it.id == edit.selectedTileId }
    val selectedId = edit.selectedTileId?.takeIf { id ->
        id == incoming?.id || visible.any { it.id == id } || childTiles.any { it.id == id }
    }
    val dragged = (incoming ?: visible.firstOrNull { it.id == selectedId })?.takeIf { edit.dragTargetIndex != null }
    val dragPane = edit.dragTargetPane ?: dragged?.pane
    val childDragIndex = edit.dragTargetIndex.takeIf { selectedId != null && childTiles.any { it.id == selectedId } }
    val committed = TilePane.entries.associateWith { pane -> visible.filter { it.pane == pane } }
    val roles = committed.values.fold(emptyMap<String, TileColorRole>()) { roles, tiles ->
        roles + assignColorRoles(packTiles(tiles, columns), columns)
    }

    /** The color role of the grid tile [id]; a new tile dragged in has none yet and borrows one. */
    fun roleOf(id: String): TileColorRole = roles[id] ?: TileColorRole.Primary

    /** [pane]'s tiles packed in preview order: the dragged tile leaves its grid and joins [dragPane]'s at its target. */
    fun placementsOf(pane: TilePane): List<TilePlacement> {
        val tiles = committed.getValue(pane)
        if (dragged == null) return packTiles(tiles, columns)
        val rest = tiles.filterNot { it.id == dragged.id }
        if (pane != dragPane) return packTiles(rest, columns)
        val index = edit.dragTargetIndex!!.coerceIn(0, rest.size)
        return packTiles(rest.toMutableList().apply { add(index, dragged.copy(pane = pane)) }, columns)
    }
    val placements = placementsOf(TilePane.Main)
    val extraPlacements = placementsOf(TilePane.Extra)

    /** The tile as the screen draws it, whether it sits on the grid or in the open panel. */
    fun uiOf(placement: TilePlacement, colorRole: TileColorRole, parentFolderId: String? = null): StartTileUi {
        val widget = placement.tile.kind as? TileKind.Widget
        val facts = widget?.takeIf { !it.isEmpty }?.let(widgets)
        return StartTileUi(
            placement = placement,
            colorRole = colorRole,
            appLabel = when (val kind = placement.tile.kind) {
                is TileKind.App -> appLabels[kind.app]
                is TileKind.Shortcut -> shortcuts?.get(kind.shortcut) ?: kind.label
                else -> null
            },
            prompt = if (placement.tile.kind == TileKind.Weather) {
                weather.prompt()
            } else if (widget?.isEmpty == true) {
                TilePrompt.ChooseWidget
            } else {
                TilePrompt.ShowPhotos.takeIf { photos.needsAccessPrompt(placement.tile, settings.livePhotos) }
            },
            slideshowChoice = photos.gallery.tileSlideshowChoice(placement.tile).takeIf { settings.livePhotos },
            clockChoice = clockApps.tileClockChoice(placement.tile),
            allowedSizes = widget?.let {
                when {
                    it.isEmpty -> WIDGET_SIZES
                    facts != null -> allowedWidgetSizes(facts.limits, grid)
                    else -> listOf(placement.tile.size)
                }
            },
            widgetLabel = facts?.label,
            parentFolderId = parentFolderId,
            isOpen = placement.tile.id == openFolderTile?.id,
        )
    }

    val childPlacements = packTiles(
        if (selectedId != null && childDragIndex != null) childTiles.withTileMoved(selectedId, childDragIndex) else childTiles,
        columns,
    )
    val childRoles = assignColorRoles(packTiles(childTiles, columns), columns)
    return StartUiState(
        tiles = placements.map { uiOf(it, roleOf(it.tile.id)) },
        rowCount = placements.rowCount(),
        extraTiles = extraPlacements.map { uiOf(it, roleOf(it.tile.id)) },
        extraRowCount = extraPlacements.rowCount(),
        openFolder = (openFolderTile?.kind as? TileKind.Folder)?.let { folder ->
            OpenFolderUi(
                tileId = openFolderTile.id,
                name = folder.name,
                children = childPlacements.map { uiOf(it, childRoles.getValue(it.tile.id), parentFolderId = openFolderTile.id) },
                rowCount = childPlacements.rowCount(),
            )
        },
        selectedTileId = selectedId,
        isDragging = dragged != null || childDragIndex != null || incoming != null,
        incoming = incoming,
        isPickingShape = edit.pickingShape && selectedId != null,
        isPickingWidget = edit.pickingWidget && selectedId != null,
        grid = grid,
        showTileLabels = settings.showTileLabels,
        showSettingsButton = settings.showSettingsButton,
        showAllAppsButton = settings.showAllAppsButton,
        largeTileShortcuts = settings.largeTileShortcuts,
        themeTileShortcuts = settings.themeTileShortcuts,
        tileSpacing = settings.tileSpacing,
        closeAppsIntoTiles = settings.closeAppsIntoTiles,
        backgroundMode = settings.backgroundMode,
        wallpaperDimPercent = settings.wallpaperDimPercent,
        glassTiles = settings.glassTiles && settings.backgroundMode == BackgroundMode.Wallpaper,
    )
}
