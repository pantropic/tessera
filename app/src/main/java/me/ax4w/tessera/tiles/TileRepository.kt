// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.widgets.cleanUpWidgets as cleanUpWidgetSlots

private val Context.tileLayoutStore: DataStore<TileLayout> by dataStore(
    fileName = "tile_layout.json",
    serializer = TileLayoutSerializer,
    // A corrupt file falls back to an unseeded layout, which recreates the starter tiles.
    corruptionHandler = ReplaceFileCorruptionHandler { TileLayout() },
)

/**
 * Reads and edits the start screen layout.
 *
 * The layout is one small JSON document in DataStore. Every edit is an atomic
 * read-modify-write, so concurrent edits (e.g. pinning from the app list while the start
 * screen reorders) never lose updates.
 */
class TileRepository(context: Context) {

    private val store = context.tileLayoutStore

    /** The current layout; emits again after every edit. */
    val layout: Flow<TileLayout> = store.data

    /** Tiles in storage order, before filtering and placement. */
    val tiles: Flow<List<Tile>> = layout.map { it.tiles }

    /**
     * Adds a tile for [kind] (an app or one of Tessera's own kinds) at the end of the start screen.
     * Does nothing if it is already pinned ([hasPinned]), so each kind has at most one tile.
     */
    suspend fun pin(kind: TileKind, size: TileSize = TileSize.Medium) = edit { tiles ->
        if (tiles.hasPinned(kind)) tiles else tiles + newTile(newId(), kind, size)
    }

    /** Pins each of [apps] as a medium tile at the end, skipping those already on the home screen. */
    suspend fun pinApps(apps: List<AppKey>) = edit { tiles ->
        apps.distinct().fold(tiles) { all, app ->
            val kind = TileKind.App(app)
            if (all.hasPinned(kind)) all else all + newTile(newId(), kind, TileSize.Medium)
        }
    }

    /**
     * Adds an empty widget slot at the end of the start screen. Unlike [pin] this can be done any
     * number of times: every slot gets its own id.
     *
     * @return the new tile's id, for callers that fill the slot right away.
     */
    suspend fun pinWidgetSlot(size: TileSize = TileSize.Medium): String {
        val id = newId()
        edit { tiles -> tiles + newTile(id, TileKind.Widget(slotId = id), size) }
        return id
    }

    /**
     * Puts [widget] into the slot tile [id] and gives the tile [size], which fits the widget. With
     * [visibleIds] (the grid with gaps), the new size moves the tiles in its way, as a resize does.
     */
    suspend fun fillWidgetSlot(
        id: String,
        widget: TileKind.Widget,
        size: TileSize,
        visibleIds: Set<String>? = null,
        columns: Int = START_GRID_COLUMNS,
        span: TileSpan? = null,
    ) =
        edit { it.withWidgetFilled(id, widget, size, visibleIds, columns, span) }

    /**
     * Reorders a layout from before the 1×1 grid so it looks as it did ([inOneByOneGridOrder]), once:
     * [visibleOf] gives the tiles the start screen shows. Does nothing for a current layout.
     */
    suspend fun migrateToOneByOneGrid(visibleOf: (List<Tile>) -> List<Tile>) {
        store.updateData { layout ->
            if (layout.gridVersion >= ONE_BY_ONE_GRID_VERSION) return@updateData layout
            layout.copy(tiles = layout.tiles.inOneByOneGridOrder(visibleOf(layout.tiles)), gridVersion = ONE_BY_ONE_GRID_VERSION)
        }
    }

    /** Forgets every saved cell, so the grid with gaps starts from the packing next time. */
    suspend fun forgetStartCells() = edit { it.withoutStartCells() }

    /**
     * Repairs the layout after apps came or went (see [cleanUpWidgets]): slots whose provider is
     * no longer installed become empty slots.
     *
     * @return the widget ids the caller must free in the widget host.
     */
    suspend fun cleanUpWidgets(
        hostIds: Collection<Int>,
        isProviderAvailable: (WidgetProvider) -> Boolean,
        keepIds: Set<Int>,
    ): List<Int> {
        var idsToDelete = emptyList<Int>()
        store.updateData { layout ->
            val cleanup = cleanUpWidgetSlots(layout.tiles, hostIds, keepIds, isProviderAvailable)
            idsToDelete = cleanup.idsToDelete
            layout.copy(tiles = cleanup.tiles)
        }
        return idsToDelete
    }

    /**
     * Replaces the whole layout with [layout] from a backup and frees every widget id the host holds:
     * [layout] must come from [me.ax4w.tessera.backup.withWidgetsEmptied], so nothing references an id
     * and all of them are leftovers of this install.
     *
     * @return the widget ids the caller must free in the widget host.
     */
    suspend fun replaceLayout(layout: TileLayout, hostIds: Collection<Int>): List<Int> {
        var idsToDelete = emptyList<Int>()
        store.updateData {
            val cleanup = cleanUpWidgetSlots(layout.tiles, hostIds, emptySet()) { true }
            idsToDelete = cleanup.idsToDelete
            layout.copy(tiles = cleanup.tiles)
        }
        return idsToDelete
    }

    /**
     * Creates a folder called [name] (stored as given: callers pass it through [sanitizeFolderName]) at the end of the start screen,
     * holding [apps]; apps that are pinned as tiles move into it.
     */
    suspend fun createFolder(name: String, apps: List<AppKey>) = edit { tiles ->
        tiles.withFolderCreated(newId(), name, apps, randomShape(TileSize.Medium))
    }

    /** Adds [apps] to the folder tile [folderTileId]; apps pinned as tiles move into it. */
    suspend fun addToFolder(folderTileId: String, apps: List<AppKey>) = edit { tiles ->
        tiles.withAppsAddedToFolder(folderTileId, apps)
    }

    /** Moves the grid tile [tileId] into the folder tile [folderTileId]. */
    suspend fun moveToFolder(tileId: String, folderTileId: String) = edit { it.withTileMovedToFolder(tileId, folderTileId) }

    /** Turns the grid tile [tileId] into a folder called [name] (passed through [sanitizeFolderName]) that holds it. */
    suspend fun turnIntoFolder(tileId: String, name: String) = edit { it.withTileTurnedIntoFolder(tileId, name) }

    /** Takes the folder child [childTileId] out of its folder: back to its old grid spot if it came from there, or unpinned. */
    suspend fun removeFromFolder(childTileId: String, backToGrid: Boolean = true) = edit { tiles ->
        tiles.withFolderChildRemoved(childTileId, backToGrid)
    }

    /** Dissolves the folder tile [folderTileId], putting its apps back on the grid in its place. */
    suspend fun ungroupFolder(folderTileId: String) = edit { tiles -> tiles.withFolderUngrouped(folderTileId) }

    /** Renames the folder tile [folderTileId]; a blank [name] keeps the current one. */
    suspend fun renameFolder(folderTileId: String, name: String) = edit { tiles ->
        tiles.withFolderRenamed(folderTileId, name)
    }

    /** Changes the folder child [childTileId] with [transform] (its size or slideshow choice). */
    suspend fun updateFolderChild(childTileId: String, transform: (FolderApp) -> FolderApp) = edit { tiles ->
        tiles.withFolderChildUpdated(childTileId, transform)
    }

    /** Moves the folder child [childTileId] to [toIndex] among its folder's children (clamped). */
    suspend fun moveFolderChild(childTileId: String, toIndex: Int) = edit { tiles ->
        tiles.withFolderChildMoved(childTileId, toIndex)
    }

    /** Removes the tile with [id]. */
    suspend fun unpin(id: String) = edit { tiles -> tiles.filterNot { it.id == id } }

    /** Removes every tile of [kind], e.g. an app's tile after the app was uninstalled. */
    suspend fun unpinKind(kind: TileKind) = edit { tiles -> tiles.filterNot { it.kind == kind } }

    /**
     * Changes the size of the tile with [id]. Its stored shape is kept even if the new size does
     * not allow it; [effectiveShape] falls back meanwhile, and the shape returns on a size that fits.
     */
    suspend fun resize(id: String, size: TileSize, span: TileSpan? = null) = edit { tiles ->
        tiles.withTileUpdated(id) { it.copy(size = size, span = span) }
    }

    /** Like [resize] on the grid with gaps: neighbors in the new footprint's way move and keep their new cells. */
    internal suspend fun resizeOnStart(
        id: String,
        size: TileSize,
        visibleIds: Set<String>,
        columns: Int = START_GRID_COLUMNS,
        span: TileSpan? = null,
    ) =
        edit { it.withStartTileResized(id, size, visibleIds, columns, span) }

    /** Stores [shape] for the tile with [id]; null restores the default shape. */
    suspend fun setShape(id: String, shape: TileShape?) = edit { tiles ->
        tiles.withTileUpdated(id) { it.copy(shape = shape) }
    }

    /** Replaces the tile with [id] by [transform] of it, for per-tile choices (photo slideshow, clock face). */
    suspend fun updateTile(id: String, transform: (Tile) -> Tile) = edit { tiles -> tiles.withTileUpdated(id, transform) }

    /** Sets whether the app tile [id] shows shortcut buttons ([show]) and which shortcuts are kept off them. */
    suspend fun setTileShortcuts(id: String, show: Boolean, hidden: Set<String>) = edit { tiles ->
        tiles.withTileUpdated(id) { it.copy(showShortcuts = show, hiddenShortcuts = hidden) }
    }

    /**
     * Moves the tile with [id] to [toIndex] in the display order (clamped to the list), for the grid
     * without gaps. Saved cells are dropped, so a later switch to gaps starts from this order.
     */
    suspend fun move(id: String, toIndex: Int) = edit { tiles -> tiles.withTileMoved(id, toIndex).withoutStartCells() }

    /** Puts the visible tiles of the packed grid into [order] after a drop; hidden tiles keep their place. */
    internal suspend fun reorderVisible(order: List<String>) = edit { it.withVisibleOrder(order) }

    /** Moves a tile on the grid with gaps in reading order, for screen readers. */
    internal suspend fun moveOnStartBy(
        id: String,
        delta: Int,
        visibleIds: Set<String>,
        columns: Int = START_GRID_COLUMNS,
    ) =
        edit { it.withStartTileMovedBy(id, delta, visibleIds, columns) }

    /** Drops a tile on the grid with gaps; saves its cell and its neighbors' in the same transaction. */
    internal suspend fun moveOnStart(
        id: String,
        target: TileCell,
        visibleIds: Set<String>,
        columns: Int = START_GRID_COLUMNS,
    ) =
        edit { it.withStartTileMoved(id, target, visibleIds, columns) }

    /**
     * Creates the starter layout on first run. Returns without changes if the layout was
     * already seeded once, even if it is empty now. Tiles pinned before seeding (e.g. from the
     * app list) are kept after the starter tiles; starter tiles they duplicate are skipped.
     */
    suspend fun seedIfNeeded(starter: () -> List<Pair<TileKind, TileSize>>) {
        store.updateData { layout ->
            if (layout.seeded) return@updateData layout
            val pinnedKinds = layout.tiles.map { it.kind }.toSet()
            val starterTiles = starter()
                .filterNot { (kind, _) -> kind in pinnedKinds }
                .map { (kind, size) -> Tile(newId(), kind, size) }
            TileLayout(tiles = starterTiles + layout.tiles, seeded = true)
        }
    }

    /** Whether a tile of [kind] is currently pinned. */
    fun isPinned(kind: TileKind): Flow<Boolean> = tiles.map { tiles -> tiles.any { it.kind == kind } }

    private suspend fun edit(transform: (List<Tile>) -> List<Tile>) {
        store.updateData { it.copy(tiles = transform(it.tiles)) }
    }

    private fun newId(): String = UUID.randomUUID().toString()

    /**
     * A tile the user adds, with a [randomShape]. Starter tiles ([seedIfNeeded]) keep their kind's
     * default shape instead, so the first start screen looks as designed.
     */
    private fun newTile(id: String, kind: TileKind, size: TileSize): Tile = Tile(id, kind, size, randomShape(size))
}

/**
 * Encodes [TileLayout] as JSON. Unknown fields are ignored and unknown enum values (such as a tile
 * shape added by a newer build) fall back to the field's default, so older builds can read newer
 * files. Fields added later get defaults, so newer builds can read older files.
 *
 * Tiles are decoded one by one and undecodable ones (a kind this build does not know, e.g. the
 * removed music tile, or a malformed entry) are dropped, so one bad tile never costs the whole
 * layout. Only a file that is not a JSON object is reported as corrupt.
 */
internal object TileLayoutSerializer : Serializer<TileLayout> {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
    }

    override val defaultValue: TileLayout = TileLayout()

    override suspend fun readFrom(input: InputStream): TileLayout {
        val root = try {
            json.parseToJsonElement(input.readBytes().decodeToString()) as? JsonObject
                ?: throw CorruptionException("Tile layout is not a JSON object")
        } catch (e: SerializationException) {
            throw CorruptionException("Unreadable tile layout", e)
        }
        return fromJson(root)
    }

    /**
     * Decodes a layout from its JSON object tile by tile, dropping the tiles that cannot be decoded.
     * A layout without `gridVersion` is from before the 1×1 grid ([LEGACY_GRID_VERSION]); see
     * [migrateToOneByOneGrid]. Shared with the backup document.
     */
    fun fromJson(root: JsonObject): TileLayout = TileLayout(
        tiles = (root["tiles"] as? JsonArray).orEmpty().mapNotNull(::decodeTileOrNull),
        seeded = (root["seeded"] as? JsonPrimitive)?.booleanOrNull ?: false,
        gridVersion = (root["gridVersion"] as? JsonPrimitive)?.intOrNull ?: LEGACY_GRID_VERSION,
    )

    /** Encodes [layout] as the JSON object that is stored on disk; the backup document embeds it unchanged. */
    fun toJson(layout: TileLayout): JsonElement = json.encodeToJsonElement(TileLayout.serializer(), layout)

    /** Decodes one stored tile, or returns null if it is unknown or malformed. */
    private fun decodeTileOrNull(element: JsonElement): Tile? = try {
        json.decodeFromJsonElement(Tile.serializer(), element)
    } catch (_: SerializationException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    override suspend fun writeTo(t: TileLayout, output: OutputStream) {
        output.write(json.encodeToString(TileLayout.serializer(), t).encodeToByteArray())
    }
}
