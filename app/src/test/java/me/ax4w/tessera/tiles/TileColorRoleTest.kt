// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.tiles

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import me.ax4w.tessera.tiles.TileSize.Large
import me.ax4w.tessera.tiles.TileSize.Medium
import me.ax4w.tessera.tiles.TileSize.Small
import me.ax4w.tessera.tiles.TileSize.Wide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** Tests for [assignColorRoles] and the role-to-color mapping. */
class TileColorRoleTest {

    @Test
    fun everyTileGetsARole() {
        val placements = packTiles(tiles(Wide, Small, Medium, Large, Small))
        assertEquals(placements.map { it.tile.id }.toSet(), assignColorRoles(placements).keys)
    }

    @Test
    fun assignmentIsDeterministic() {
        val placements = packTiles(tiles(Wide, Medium, Medium, Small, Small, Large, Medium))
        assertEquals(assignColorRoles(placements), assignColorRoles(placements))
    }

    @Test
    fun aLoneTileKeepsItsPreferredRole() {
        val placements = packTiles(listOf(tile("anything")))
        assertEquals(preferredColorRole("anything"), assignColorRoles(placements).getValue("anything"))
    }

    @Test
    fun neighborsOnTheStartAndTopEdgesDiffer() {
        // With three roles and at most one start and one top neighbor per medium tile, a
        // differing role always exists.
        val placements = packTiles(List(30) { tile("tile-$it") })
        val roles = assignColorRoles(placements)
        for (placement in placements) {
            val role = roles.getValue(placement.tile.id)
            placements.firstOrNull { it.covers(placement.column - 1, placement.row) }?.let { left ->
                assertNotEquals("${placement.tile.id} vs start neighbor", roles.getValue(left.tile.id), role)
            }
            placements.firstOrNull { it.covers(placement.column, placement.row - 1) }?.let { top ->
                assertNotEquals("${placement.tile.id} vs top neighbor", roles.getValue(top.tile.id), role)
            }
        }
    }

    @Test
    fun smallTilesAvoidEveryNeighborAlongTheirEdges() {
        val placements = packTiles(tiles(Small, Small, Small, Small, Small, Small, Small, Small))
        val roles = assignColorRoles(placements)
        // Two blocks side by side: t0-t3 at columns 0-1, t4-t7 at columns 2-3 (rows 0-1).
        val edges = listOf("t0" to "t1", "t0" to "t2", "t1" to "t3", "t2" to "t3", "t1" to "t4", "t3" to "t6", "t6" to "t7")
        for ((a, b) in edges) assertNotEquals("$a vs $b", roles.getValue(a), roles.getValue(b))
    }

    @Test
    fun preferredRoleIsStableAndCoversAllRoles() {
        assertEquals(preferredColorRole("abc"), preferredColorRole("abc"))
        val used = (0 until 100).map { preferredColorRole("id-$it") }.toSet()
        assertEquals(TileColorRole.entries.toSet(), used)
    }

    @Test
    fun rolesMapToTheirContainerColors() {
        val scheme = lightColorScheme(
            primaryContainer = Color.Red,
            onPrimaryContainer = Color.White,
            secondaryContainer = Color.Green,
            onSecondaryContainer = Color.Black,
            tertiaryContainer = Color.Blue,
            onTertiaryContainer = Color.Yellow,
        )
        assertEquals(TileColors(Color.Red, Color.White), TileColorRole.Primary.colorsIn(scheme))
        assertEquals(TileColors(Color.Green, Color.Black), TileColorRole.Secondary.colorsIn(scheme))
        assertEquals(TileColors(Color.Blue, Color.Yellow), TileColorRole.Tertiary.colorsIn(scheme))
    }
}
