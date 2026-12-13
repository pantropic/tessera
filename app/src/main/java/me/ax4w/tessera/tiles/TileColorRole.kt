// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color

/**
 * Which tonal container a tile is drawn with. Mixing the three keeps the grid lively while every
 * color still comes from the wallpaper-based scheme.
 */
enum class TileColorRole { Primary, Secondary, Tertiary }

/**
 * Assigns a color role to every placed tile, keyed by tile id.
 *
 * Each tile starts from a stable hash of its id. If a tile touching its start or top edge already
 * has that role, the role rotates to the next one that differs from all those neighbors, so
 * adjacent tiles rarely share a color. Tiles are visited in reading order, which guarantees their
 * start and top neighbors are decided first. The result depends only on the placements and
 * [sharedRole].
 *
 * @param sharedRole when set, every tile gets this role instead of the mix (the "Tile color" setting).
 */
fun assignColorRoles(
    placements: List<TilePlacement>,
    columns: Int = START_GRID_COLUMNS,
    sharedRole: TileColorRole? = null,
): Map<String, TileColorRole> {
    if (sharedRole != null) return placements.associate { it.tile.id to sharedRole }
    val owners = cellOwners(placements, columns)
    val roles = HashMap<String, TileColorRole>(placements.size)
    placements.sortedWith(compareBy({ it.row }, { it.column })).forEach { placement ->
        val neighborRoles = placement.edgeNeighbors(owners).mapNotNullTo(HashSet()) { roles[it] }
        val preferred = preferredColorRole(placement.tile.id)
        roles[placement.tile.id] = rotationFrom(preferred).firstOrNull { it !in neighborRoles } ?: preferred
    }
    return roles
}

/** The role a tile gets when no neighbor is in the way; stable across runs for the same id. */
internal fun preferredColorRole(tileId: String): TileColorRole {
    val roles = TileColorRole.entries
    return roles[Math.floorMod(tileId.hashCode(), roles.size)]
}

/** All roles, starting at [start] and continuing in declaration order. */
private fun rotationFrom(start: TileColorRole): List<TileColorRole> {
    val roles = TileColorRole.entries
    return List(roles.size) { roles[(start.ordinal + it) % roles.size] }
}

/** Ids of the tiles directly before this tile's start edge and above its top edge. */
private fun TilePlacement.edgeNeighbors(owners: List<Array<String?>>): Set<String> = buildSet {
    if (column > 0) {
        for (r in row until endRow) owners.getOrNull(r)?.get(column - 1)?.let(::add)
    }
    if (row > 0) {
        val above = owners[row - 1]
        for (c in column until endColumn.coerceAtMost(above.size)) above[c]?.let(::add)
    }
}

/** A row-major map from each grid cell to the id of the tile covering it, or null. */
private fun cellOwners(placements: List<TilePlacement>, columns: Int): List<Array<String?>> {
    val owners = List(placements.rowCount()) { arrayOfNulls<String>(columns) }
    for (placement in placements) {
        for (r in placement.row until placement.endRow) {
            for (c in placement.column until placement.endColumn.coerceAtMost(columns)) {
                owners[r][c] = placement.tile.id
            }
        }
    }
    return owners
}

/**
 * A tile's background and foreground colors.
 *
 * @property container the tile surface.
 * @property content text and icons on the tile.
 */
@Immutable
data class TileColors(val container: Color, val content: Color)

/** Picks this role's container/on-container pair from [scheme]. */
fun TileColorRole.colorsIn(scheme: ColorScheme): TileColors = when (this) {
    TileColorRole.Primary -> TileColors(scheme.primaryContainer, scheme.onPrimaryContainer)
    TileColorRole.Secondary -> TileColors(scheme.secondaryContainer, scheme.onSecondaryContainer)
    TileColorRole.Tertiary -> TileColors(scheme.tertiaryContainer, scheme.onTertiaryContainer)
}

/** This role's colors in the current [MaterialTheme]. */
@Composable
@ReadOnlyComposable
fun TileColorRole.colors(): TileColors = colorsIn(MaterialTheme.colorScheme)
