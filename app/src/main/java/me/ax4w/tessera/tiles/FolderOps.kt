// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import me.ax4w.tessera.apps.AppKey

/*
 * Pure edits of the tile list that create, fill and take apart folders. Every function returns a new
 * list and leaves the input alone; the repository and the start screen's optimistic copy apply the
 * very same functions, so both always agree. An app lives in at most one place (a grid tile or one
 * folder), so every operation that puts apps into a folder first takes them out of wherever they
 * were. Pinned shortcuts follow the same rule, but they are not in the app list: they only move in from
 * the grid and always return there when taken out. A folder left without children disappears.
 */

/** Longest folder name; longer input is cut, as a name must fit one line of a tile. */
const val FOLDER_NAME_MAX_LENGTH = 30

/** The folders' children are never bigger than this; larger pinned tiles are shrunk when they move in. */
private val CHILD_SIZES = listOf(TileSize.Small, TileSize.Medium)

/**
 * The folder name to store for the user's [raw] input: trimmed and cut to [FOLDER_NAME_MAX_LENGTH],
 * or [fallback] if nothing but whitespace was typed.
 */
fun sanitizeFolderName(raw: String, fallback: String): String =
    raw.trim().take(FOLDER_NAME_MAX_LENGTH).trim().ifEmpty { fallback }

/**
 * The id of the tile a folder child is shown as in the open panel, and also the id it keeps when it
 * is taken out of the folder. Derived from the folder and the app or shortcut so it is stable across
 * edits, unique (an app is in one place) and needs no id generator in the pure operations.
 */
fun FolderApp.tileId(folderTileId: String): String = when (val kind = kind) {
    is TileKind.App -> "$folderTileId/${kind.app.packageName}/${kind.app.className}/${kind.app.userSerial}"
    // "shortcut" has no dot, so it is never an app's package name.
    is TileKind.Shortcut -> "$folderTileId/shortcut/${kind.shortcut.packageName}/${kind.shortcut.shortcutId}/${kind.shortcut.userSerial}"
}

/** The child as the app or shortcut tile it is drawn and launched as. */
fun FolderApp.toTile(folderTileId: String): Tile =
    Tile(tileId(folderTileId), kind, size, photoSlideshow = photoSlideshow, clockFace = clockFace, color = color)

/** Whether both tiles open the same thing. A shortcut's stored label does not matter: it may have changed since. */
private fun TileKind.opensSameAs(other: TileKind): Boolean =
    if (this is TileKind.Shortcut && other is TileKind.Shortcut) shortcut == other.shortcut else this == other

/** The folder tile's children as tiles, for the open panel. Empty for tiles that are not folders. */
fun Tile.folderChildTiles(): List<Tile> =
    (kind as? TileKind.Folder)?.apps.orEmpty().map { it.toTile(id) }

/**
 * Whether [kind] is already pinned, so pinning it again must not add a tile: it has a grid tile, or it is
 * a shortcut inside a folder. An app inside a folder does not count, as the app list offers to pin it.
 */
internal fun List<Tile>.hasPinned(kind: TileKind): Boolean =
    any { it.kind.opensSameAs(kind) } || pinnedShortcuts().any { it.opensSameAs(kind) }

/**
 * The tile as a folder child, or null if its kind cannot go into folders: its size is clamped to small
 * or medium, its slideshow, clock and color choices kept, and its grid position, size and shape ([gridIndex]
 * is its index in the list it was taken from)
 * remembered as the child's [FolderApp.origin].
 */
private fun Tile.asFolderApp(gridIndex: Int): FolderApp? {
    val folderable = kind as? FolderableKind ?: return null
    return FolderApp(
        kind = folderable,
        size = if (size in CHILD_SIZES) size else TileSize.Medium,
        photoSlideshow = photoSlideshow,
        origin = GridOrigin(gridIndex, size, shape, span),
        clockFace = clockFace,
        color = color,
    )
}

/**
 * The child as the grid tile it was before it moved in (its size and shape), or, without a remembered
 * origin, as a plain app tile of its child size. Its old cell is not restored: the grid may have been
 * rearranged since, so on the grid with gaps it goes below the arrangement like a newly pinned tile.
 */
private fun FolderApp.toGridTile(folderTileId: String): Tile =
    toTile(folderTileId).let { tile ->
        origin?.let { tile.copy(size = it.size, shape = it.shape, span = it.span) } ?: tile
    }

/** The next size of a folder child: small and medium swap, as bigger sizes do not exist in folders. */
fun FolderApp.nextSize(): FolderApp = copy(size = if (size == TileSize.Small) TileSize.Medium else TileSize.Small)

/** The folder (as a tile) and the child that the tile id [childTileId] stands for, or null. */
fun List<Tile>.findFolderChild(childTileId: String): Pair<Tile, FolderApp>? {
    for (tile in this) {
        val child = (tile.kind as? TileKind.Folder)?.apps?.firstOrNull { it.tileId(tile.id) == childTileId }
        if (child != null) return tile to child
    }
    return null
}

/**
 * Takes every app of [apps] out of the list (its grid tile and any folder) and returns the
 * remaining tiles together with the taken apps as folder children, in [apps] order. An app that
 * had a grid tile keeps that tile's size (clamped) and slideshow choice and remembers where the
 * tile was; one taken from another folder keeps its child settings and remembered origin. Folders
 * emptied by this are dropped.
 */
private fun List<Tile>.extractApps(apps: List<AppKey>): Pair<List<Tile>, List<FolderApp>> {
    val wanted = apps.distinct()
    val taken = HashMap<AppKey, FolderApp>()
    val remaining = mapIndexedNotNull { index, tile ->
        when (val kind = tile.kind) {
            is TileKind.App -> {
                val child = if (kind.app in wanted) tile.asFolderApp(index) else null
                if (child != null) taken[kind.app] = child
                tile.takeIf { child == null }
            }
            is TileKind.Folder -> {
                kind.apps.forEach { child -> child.app?.takeIf { it in wanted }?.let { taken[it] = child } }
                tile.copy(kind = kind.copy(apps = kind.apps.filterNot { it.app in wanted }))
            }
            else -> tile
        }
    }
    return remaining.withEmptyFoldersDropped() to wanted.map { taken[it] ?: FolderApp(it) }
}

/**
 * Creates a folder called [name] holding [apps] (in that order, without duplicates), at the end of
 * the list as a medium tile with the id [folderTileId] and the [shape]. Apps pinned as tiles move
 * into the folder, apps in other folders move over. No apps means no folder.
 */
fun List<Tile>.withFolderCreated(
    folderTileId: String,
    name: String,
    apps: List<AppKey>,
    shape: TileShape? = null,
): List<Tile> {
    if (apps.isEmpty()) return this
    val (remaining, children) = extractApps(apps)
    val folder = TileKind.Folder(folderId = folderTileId, name = name, apps = children)
    return remaining + Tile(folderTileId, folder, TileSize.Medium, shape)
}

/**
 * Adds [apps] to the folder tile [folderTileId], after its current children. Apps it already holds
 * stay where they are; apps pinned as tiles or held by other folders move in. An unknown folder
 * returns the list unchanged.
 */
fun List<Tile>.withAppsAddedToFolder(folderTileId: String, apps: List<AppKey>): List<Tile> {
    val current = (firstOrNull { it.id == folderTileId }?.kind as? TileKind.Folder) ?: return this
    val newApps = apps.distinct().filterNot { key -> current.apps.any { it.app == key } }
    if (newApps.isEmpty()) return this
    val (remaining, children) = extractApps(newApps)
    return remaining.map { tile ->
        val kind = tile.kind
        if (tile.id == folderTileId && kind is TileKind.Folder) tile.copy(kind = kind.copy(apps = kind.apps + children)) else tile
    }
}

/**
 * Moves the grid tile [tileId] into the folder tile [folderTileId], after its current children. An
 * unknown folder, or a tile that cannot go into one, returns the list unchanged.
 */
fun List<Tile>.withTileMovedToFolder(tileId: String, folderTileId: String): List<Tile> {
    val index = indexOfFirst { it.id == tileId }
    val child = getOrNull(index)?.asFolderApp(index) ?: return this
    if (none { it.id == folderTileId && it.kind is TileKind.Folder }) return this
    return filterNot { it.id == tileId }.map { tile ->
        val kind = tile.kind
        if (tile.id == folderTileId && kind is TileKind.Folder) {
            tile.copy(kind = kind.copy(apps = kind.apps.filterNot { it.kind.opensSameAs(child.kind) } + child))
        } else {
            tile
        }
    }
}

/**
 * Turns the grid tile [tileId] into a folder called [name] that holds it. The folder takes over the
 * tile's id, place, size and shape, so the start screen stays as arranged. A tile that cannot go into
 * a folder returns the list unchanged.
 */
fun List<Tile>.withTileTurnedIntoFolder(tileId: String, name: String): List<Tile> {
    val index = indexOfFirst { it.id == tileId }
    val tile = getOrNull(index) ?: return this
    val child = tile.asFolderApp(index) ?: return this
    val folder = TileKind.Folder(folderId = tileId, name = name, apps = listOf(child))
    return withTileUpdated(tileId) { Tile(tileId, folder, tile.size, tile.shape, startCell = tile.startCell, span = tile.span) }
}

/**
 * Replaces the folder child with tile id [childTileId] by [transform] applied to it. An unknown id
 * returns the list unchanged.
 */
fun List<Tile>.withFolderChildUpdated(childTileId: String, transform: (FolderApp) -> FolderApp): List<Tile> {
    val (folder, child) = findFolderChild(childTileId) ?: return this
    val kind = folder.kind as TileKind.Folder
    return withTileUpdated(folder.id) {
        it.copy(kind = kind.copy(apps = kind.apps.map { app -> if (app == child) transform(app) else app }))
    }
}

/**
 * Moves the folder child [childTileId] to [toIndex] among its folder's children, where [toIndex]
 * counts positions without the moved child (the rule of [withTileMoved]); the index is clamped.
 * An unknown id returns the list unchanged.
 */
fun List<Tile>.withFolderChildMoved(childTileId: String, toIndex: Int): List<Tile> {
    val (folder, child) = findFolderChild(childTileId) ?: return this
    val kind = folder.kind as TileKind.Folder
    val reordered = (kind.apps - child).toMutableList().apply { add(toIndex.coerceIn(0, size), child) }
    return withTileUpdated(folder.id) { it.copy(kind = kind.copy(apps = reordered)) }
}

/**
 * Takes the folder child [childTileId] out of its folder. With [backToGrid] a child that came from
 * the grid becomes its tile again at its old index (clamped to the list, with its old size and
 * shape); an app added straight from the app list just leaves the folder, staying available in the app
 * list, while a shortcut without a remembered origin goes to the end of the grid, as nothing
 * else lists it. Without [backToGrid] it is simply taken out. A folder left empty is dropped. An unknown id
 * returns the list unchanged.
 */
fun List<Tile>.withFolderChildRemoved(childTileId: String, backToGrid: Boolean = true): List<Tile> {
    val (folder, child) = findFolderChild(childTileId) ?: return this
    val kind = folder.kind as TileKind.Folder
    val remaining = map { tile ->
        if (tile.id == folder.id) tile.copy(kind = kind.copy(apps = kind.apps - child)) else tile
    }.withEmptyFoldersDropped()
    val index = child.origin?.index ?: remaining.size.takeIf { child.shortcut != null }
    if (!backToGrid || index == null) return remaining
    // The app may have been pinned again since; an app has one grid tile at most.
    if (remaining.any { it.kind.opensSameAs(child.kind) }) return remaining
    return remaining.toMutableList().apply { add(index.coerceIn(0, size), child.toGridTile(folder.id)) }
}

/**
 * Dissolves the folder tile [folderTileId]: its children become tiles in its place, in order,
 * so nothing vanishes; children that came from the grid get their old size and shape back. On the grid
 * with gaps the first one takes the folder's cell and the rest go below the arrangement. A child whose
 * app already has a grid tile is not duplicated. An unknown id returns the list unchanged.
 */
fun List<Tile>.withFolderUngrouped(folderTileId: String): List<Tile> {
    val folder = firstOrNull { it.id == folderTileId } ?: return this
    val children = (folder.kind as? TileKind.Folder)?.apps.orEmpty()
        .filterNot { child -> any { it.kind.opensSameAs(child.kind) } }
    return flatMap { tile ->
        if (tile.id == folder.id) {
            children.map { it.toGridTile(folder.id) }
                .mapIndexed { index, tile -> if (index == 0) tile.copy(startCell = folder.startCell) else tile }
        } else {
            listOf(tile)
        }
    }
}

/** Renames the folder tile [folderTileId]; a blank [name] keeps the current name. */
fun List<Tile>.withFolderRenamed(folderTileId: String, name: String): List<Tile> =
    map { tile ->
        val kind = tile.kind
        if (tile.id == folderTileId && kind is TileKind.Folder) {
            tile.copy(kind = kind.copy(name = sanitizeFolderName(name, fallback = kind.name)))
        } else {
            tile
        }
    }

/** Removes folders that hold nothing. */
fun List<Tile>.withEmptyFoldersDropped(): List<Tile> =
    filterNot { (it.kind as? TileKind.Folder)?.apps?.isEmpty() == true }
