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
import me.ax4w.tessera.settings.BadgeCorner
import me.ax4w.tessera.settings.DEFAULT_TOP_SPACING_DP
import me.ax4w.tessera.settings.LauncherSettings
import me.ax4w.tessera.settings.TileColorSource
import me.ax4w.tessera.settings.TileSpacing
import me.ax4w.tessera.settings.TilesPerRow
import me.ax4w.tessera.tiles.FolderableKind
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TileColorRole
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.TilePaint
import me.ax4w.tessera.tiles.TilePlacement
import me.ax4w.tessera.tiles.TileShape
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.assignColorRoles
import me.ax4w.tessera.tiles.effectiveShape
import me.ax4w.tessera.tiles.folderChildTiles
import me.ax4w.tessera.tiles.isShortcutVisible
import me.ax4w.tessera.tiles.moveStartTile
import me.ax4w.tessera.tiles.packTiles
import me.ax4w.tessera.tiles.packedOrderAfterDrop
import me.ax4w.tessera.tiles.paint
import me.ax4w.tessera.tiles.placeStartTiles
import me.ax4w.tessera.tiles.rowCount
import me.ax4w.tessera.tiles.withTileMoved
import me.ax4w.tessera.weather.WeatherState
import me.ax4w.tessera.widgets.GridDp
import me.ax4w.tessera.widgets.WidgetFacts
import me.ax4w.tessera.widgets.allowedWidgetSizes
import me.ax4w.tessera.widgets.widgetSizes

/**
 * One tile as the start screen draws it.
 *
 * @property placement the tile and its grid position.
 * @property colorRole which tonal palette the tile uses.
 * @property paint what the tile is colored with; [colorRole] applies only to the theme.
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
 * @property parentFolderId for an app or shortcut shown in an open folder's panel, the folder tile's id; null
 *   for tiles on the grid.
 * @property clockContentScale scale of the visible clock and its available width.
 * @property badgeScale size of the count badge relative to its default size.
 * @property isOpen whether this is a folder whose panel is open.
 */
@Immutable
data class StartTileUi(
    val placement: TilePlacement,
    val colorRole: TileColorRole,
    val paint: TilePaint = TilePaint.Theme,
    val appLabel: String?,
    val prompt: TilePrompt? = null,
    val slideshowChoice: Boolean? = null,
    val clockChoice: Boolean? = null,
    val allowedSizes: List<TileSize>? = null,
    val widgetLabel: String? = null,
    val parentFolderId: String? = null,
    val clockContentScale: Float = 1f,
    val badgeScale: Float = 1f,
    val isOpen: Boolean = false,
) {
    /** The underlying tile. */
    val tile: Tile get() = placement.tile

    /** The shape the tile is drawn with (see [effectiveShape]). */
    val shape: TileShape get() = effectiveShape(placement.tile)

    /** The folder this tile is, or null for other tiles. */
    val folder: TileKind.Folder? get() = placement.tile.kind as? TileKind.Folder

    /** Whether the tile offers "Add to folder": an app or pinned shortcut on the grid. */
    val canAddToFolder: Boolean get() = placement.tile.kind is FolderableKind && parentFolderId == null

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
 * @property tiles visible tiles at their positions, in preview positions while a tile is dragged.
 * @property rowCount rows used by [tiles].
 * @property openFolder the folder whose panel is open, or null.
 * @property selectedTileId the tile being edited (a grid tile or an app in the open panel);
 *   non-null exactly while in edit mode.
 * @property isPickingShape whether the shape picker is open for the selected tile.
 * @property isPickingWidget whether the widget picker is open for the selected widget slot.
 * @property grid the grid's cell size in dp; the picker derives each widget's default size from it.
 * @property showTileLabels whether tiles show their names (a user setting).
 * @property buttonColorRole palette role for the start buttons.
 * @property buttonsBesideTiles whether to reserve a column for the visible start buttons.
 * @property showSettingsButton whether the round settings button shows (a user setting).
 * @property showSearchButton whether the app search button shows.
 * @property showAllAppsButton whether the "All apps" button shows (a user setting).
 * @property largeTileShortcuts whether large app tiles show their app's shortcuts (a user setting).
 * @property badgeCorner which corner holds the notification count.
 * @property themeTileShortcuts whether those shortcut buttons' icons follow the icon theme (a user setting).
 * @property tileSpacing the gap between tiles (a user setting).
 * @property closeAppsIntoTiles whether apps swiped away land on their tiles (an experimental user setting).
 * @property backgroundMode what is drawn behind the tiles (a user setting).
 * @property wallpaperDimPercent how much the wallpaper is darkened behind the tiles (a user setting).
 * @property glassTiles whether grid tiles and an open folder's panel are see-through over the wallpaper
 *   (the "Glass tiles" setting). Only over the wallpaper: on a solid background they would merely
 *   look paler.
 * @property ownTileColors the user's own colors, which a single tile can be given.
 * @property tileGaps whether grid tiles stay on the cells they were dropped on, gaps included (a user
 *   setting); otherwise the grid is packed in order.
 */
@Immutable
data class StartUiState(
    val tiles: List<StartTileUi> = emptyList(),
    val rowCount: Int = 0,
    val openFolder: OpenFolderUi? = null,
    val selectedTileId: String? = null,
    val isPickingShape: Boolean = false,
    val isPickingWidget: Boolean = false,
    val grid: GridDp = GridDp.Typical,
    val showTileLabels: Boolean = true,
    val hideFolderNames: Boolean = false,
    val topSpacingDp: Int = DEFAULT_TOP_SPACING_DP,
    val buttonColorRole: TileColorRole = TileColorRole.Secondary,
    val buttonsBesideTiles: Boolean = false,
    val showSettingsButton: Boolean = true,
    val showSearchButton: Boolean = false,
    val showAllAppsButton: Boolean = true,
    val largeTileShortcuts: Boolean = true,
    val badgeCorner: BadgeCorner = BadgeCorner.TopEnd,
    val themeTileShortcuts: Boolean = true,
    val tileSpacing: TileSpacing = TileSpacing.Normal,
    val closeAppsIntoTiles: Boolean = false,
    val backgroundMode: BackgroundMode = BackgroundMode.Wallpaper,
    val wallpaperDimPercent: Int = 0,
    val glassTiles: Boolean = false,
    val ownTileColors: List<Int> = emptyList(),
    val tileGaps: Boolean = false,
) {
    /** Whether the grid is in edit mode. */
    val inEditMode: Boolean get() = selectedTileId != null

    /**
     * Whether [tile] is drawn as glass. Only grid tiles are: an open folder's panel is the glass
     * there, and its apps sit on it as solid tiles (glass on glass would only shift their colors).
     */
    fun isGlass(tile: StartTileUi): Boolean = glassTiles && tile.parentFolderId == null

    /** The tile being edited, or null outside edit mode. */
    val selectedTile: StartTileUi? get() = selectedTileId?.let(::tileOf)

    /** The tile [id] on the grid or in the open folder's panel, or null if neither shows it. */
    fun tileOf(id: String): StartTileUi? =
        tiles.firstOrNull { it.tile.id == id } ?: openFolder?.children?.firstOrNull { it.tile.id == id }
}

/**
 * The view model's private edit-mode state.
 *
 * @property selectedTileId the selected tile, or null outside edit mode.
 * @property dragTarget while dragging, where the selected tile would land; null when not dragging.
 * @property pickingShape whether the shape picker is open for the selected tile.
 * @property pickingWidget whether the widget picker is open for the selected widget slot.
 */
internal data class EditState(
    val selectedTileId: String? = null,
    val dragTarget: DragTarget? = null,
    val pickingShape: Boolean = false,
    val pickingWidget: Boolean = false,
)

/** Where a dragged tile would land; the grid and the open panel preview it while the finger is down. */
internal sealed interface DragTarget {

    /**
     * A position among the apps of the open folder.
     *
     * @property index the position, counted without the dragged tile.
     */
    data class Index(val index: Int) : DragTarget

    /**
     * A cell of the grid, kept inside the grid when applied. With gaps ([LauncherSettings.tileGaps]) the
     * tile stays there; without, the packing closes the gaps the drop leaves
     * ([me.ax4w.tessera.tiles.packedOrderAfterDrop]).
     *
     * @property cell the cell for the tile's top-start corner.
     */
    data class Cell(val cell: TileCell) : DragTarget
}

/**
 * Tiles that should be shown: everything except app tiles whose app is not installed and shortcut
 * tiles that are not in [shortcuts] (removed, disabled, their app gone). Folders lose
 * such apps and shortcuts the same way, and disappear if none is left. While [appLabels] is empty
 * (the app list has not loaded yet) every app tile counts as visible, and while [shortcuts] is null
 * every shortcut tile does, so tiles don't flash away during startup. Hidden tiles and apps stay in
 * storage and return if the app or shortcut does.
 */
internal fun visibleTiles(
    stored: List<Tile>,
    appLabels: Map<AppKey, String>,
    shortcuts: Map<ShortcutKey, String>? = null,
): List<Tile> {
    if (appLabels.isEmpty() && shortcuts == null) return stored

    fun isAvailable(kind: FolderableKind): Boolean = when (kind) {
        is TileKind.App -> appLabels.isEmpty() || kind.app in appLabels
        is TileKind.Shortcut -> isShortcutVisible(kind.shortcut, shortcuts)
    }
    return stored.mapNotNull { tile ->
        when (val kind = tile.kind) {
            is FolderableKind -> tile.takeIf { isAvailable(kind) }
            is TileKind.Folder -> {
                val available = kind.apps.filter { isAvailable(it.kind) }
                tile.copy(kind = kind.copy(apps = available)).takeIf { available.isNotEmpty() || kind.apps.isEmpty() }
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
 * Positions follow the drag preview; color roles follow the committed layout so tiles keep their
 * colors while others move around a drag. A drag on the grid targets a cell: with
 * [LauncherSettings.tileGaps] the grid uses the saved cells, otherwise it is packed in order and the
 * drop picks the new order ([me.ax4w.tessera.tiles.packedOrderAfterDrop]). An app in the open folder's
 * panel can be the selected and the dragged tile too; it moves by position within the panel only.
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
    columns: Int = settings.tilesPerRow.columns,
    openFolderId: String? = null,
    shortcuts: Map<ShortcutKey, String>? = null,
    clockApps: HandlerInfo = HandlerInfo(),
): StartUiState {
    val visible = visibleTiles(stored, appLabels, shortcuts)
    val openFolderTile = visible.firstOrNull { it.id == openFolderId && it.kind is TileKind.Folder }
    val childTiles = openFolderTile?.folderChildTiles().orEmpty()
    val selectedId = edit.selectedTileId?.takeIf { id -> visible.any { it.id == id } || childTiles.any { it.id == id } }
    val sharedColor = settings.tileColorMode.sharedRole
    val buttonsBesideTiles = settings.buttonsBesideTiles && settings.tilesPerRow == TilesPerRow.Two &&
        (settings.showSettingsButton || settings.showSearchButton || settings.showAllAppsButton)
    val measuredGrid = grid.copy(columns = columns)
    val committed = if (settings.tileGaps) placeStartTiles(visible, columns) else packTiles(visible, columns)
    val roles = assignColorRoles(committed, columns, sharedColor)
    val draggedOnGrid = selectedId?.takeIf { id -> visible.any { it.id == id } }
    val draggedInPanel = selectedId?.takeIf { id -> childTiles.any { it.id == id } }
    val placements = when (val target = edit.dragTarget) {
        is DragTarget.Cell if draggedOnGrid != null && settings.tileGaps -> moveStartTile(committed, draggedOnGrid, target.cell, columns)
        is DragTarget.Cell if draggedOnGrid != null -> {
            val byId = visible.associateBy { it.id }
            packTiles(packedOrderAfterDrop(committed, draggedOnGrid, target.cell, columns).map(byId::getValue), columns)
        }
        else -> committed
    }

    fun paintsOf(placed: List<TilePlacement>): Map<String, TilePaint> =
        placed.sortedWith(compareBy({ it.row }, { it.column })).withIndex().associate { (index, placement) ->
            placement.tile.id to (
                placement.tile.color.paint(settings.customTileColors) ?: when (settings.tileColorSource) {
                    TileColorSource.Theme -> TilePaint.Theme
                    TileColorSource.Custom -> TilePaint.Custom(settings.customTileColors[index % settings.customTileColors.size])
                    TileColorSource.Apps -> TilePaint.AppColor
                }
                )
        }
    val paints = paintsOf(committed)

    /** The tile as the screen draws it, whether it sits on the grid or in the open panel. */
    fun uiOf(placement: TilePlacement, colorRole: TileColorRole, paint: TilePaint?, parentFolderId: String? = null): StartTileUi {
        val widget = placement.tile.kind as? TileKind.Widget
        val facts = widget?.takeIf { !it.isEmpty }?.let(widgets)
        return StartTileUi(
            clockContentScale = if (
                columns == TilesPerRow.Two.columns && placement.tile.size == TileSize.Wide &&
                effectiveShape(placement.tile) == TileShape.Squircle
            ) {
                WIDE_CLOCK_SCALE
            } else {
                1f
            },
            badgeScale = measuredGrid.badgeScale(placement.tile.size, buttonsBesideTiles),
            placement = placement,
            colorRole = colorRole,
            paint = paint ?: TilePaint.Theme,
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
                val sizes = when {
                    it.isEmpty -> measuredGrid.widgetSizes()
                    facts != null -> allowedWidgetSizes(facts.limits, measuredGrid)
                    else -> listOf(placement.tile.size)
                }
                // On four columns Wide and FullWidth look identical. Keep the current one in the resize cycle.
                if (columns == TileSize.Wide.columns && TileSize.FullWidth in sizes && TileSize.Wide in sizes) {
                    sizes - if (placement.tile.size == TileSize.FullWidth) TileSize.Wide else TileSize.FullWidth
                } else {
                    sizes
                }
            },
            widgetLabel = facts?.label,
            parentFolderId = parentFolderId,
            isOpen = placement.tile.id == openFolderTile?.id,
        )
    }

    val childDragIndex = (edit.dragTarget as? DragTarget.Index)?.index?.takeIf { draggedInPanel != null }
    val childPlacements = packTiles(
        if (draggedInPanel != null && childDragIndex != null) childTiles.withTileMoved(draggedInPanel, childDragIndex) else childTiles,
        columns,
    )
    val childRoles = assignColorRoles(packTiles(childTiles, columns), columns, sharedColor)
    val childPaints = paintsOf(packTiles(childTiles, columns))
    return StartUiState(
        tiles = placements.map { uiOf(it, roles.getValue(it.tile.id), paints[it.tile.id]) },
        rowCount = placements.rowCount(),
        openFolder = (openFolderTile?.kind as? TileKind.Folder)?.let { folder ->
            OpenFolderUi(
                tileId = openFolderTile.id,
                name = folder.name,
                children = childPlacements.map {
                    uiOf(it, childRoles.getValue(it.tile.id), childPaints[it.tile.id], parentFolderId = openFolderTile.id)
                },
                rowCount = childPlacements.rowCount(),
            )
        },
        selectedTileId = selectedId,
        isPickingShape = edit.pickingShape && selectedId != null,
        isPickingWidget = edit.pickingWidget && selectedId != null,
        grid = measuredGrid,
        showTileLabels = settings.showTileLabels,
        hideFolderNames = settings.hideFolderNames,
        topSpacingDp = settings.topSpacingDp,
        buttonColorRole = sharedColor ?: TileColorRole.Secondary,
        buttonsBesideTiles = buttonsBesideTiles,
        showSettingsButton = settings.showSettingsButton,
        showSearchButton = settings.showSearchButton,
        showAllAppsButton = settings.showAllAppsButton,
        largeTileShortcuts = settings.largeTileShortcuts,
        badgeCorner = settings.badgeCorner,
        themeTileShortcuts = settings.themeTileShortcuts,
        tileSpacing = settings.tileSpacing,
        closeAppsIntoTiles = settings.closeAppsIntoTiles,
        backgroundMode = settings.backgroundMode,
        wallpaperDimPercent = settings.wallpaperDimPercent,
        glassTiles = settings.glassTiles && !settings.solidColors && settings.backgroundMode == BackgroundMode.Wallpaper,
        tileGaps = settings.tileGaps,
        ownTileColors = settings.customTileColors,
    )
}

/**
 * How much bigger a badge is with two tiles per row, so it keeps its proportion to the tile: the height of a
 * tile of [size] compared with the default grid at the same screen width and spacing.
 */
private fun GridDp.badgeScale(size: TileSize, buttonsBesideTiles: Boolean): Float {
    if (columns != TilesPerRow.Two.columns) return 1f
    val fullWidth = extent(columns) + if (buttonsBesideTiles) SIDE_BUTTON_SPACE_DP else 0f
    val medium = GridMetrics.forWidth(fullWidth, gap, TilesPerRow.Three.columns)
    val reference = medium.spanExtent(size.rows)
    return if (reference > 0f) heightOf(size) / reference else 1f
}

/** Leave a little more space around a clock spanning the full row. */
private const val WIDE_CLOCK_SCALE = 0.95f
