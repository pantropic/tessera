// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import kotlinx.serialization.Serializable

/**
 * The top-start cell of a tile's footprint on the Start grid.
 *
 * @property column zero-based column from the start edge.
 * @property row zero-based row from the top.
 */
@Serializable
data class TileCell(val column: Int, val row: Int)
