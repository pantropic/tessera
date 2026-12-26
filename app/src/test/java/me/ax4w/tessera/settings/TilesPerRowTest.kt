// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import org.junit.Assert.assertEquals
import org.junit.Test

/** Tests the stored "Tiles per row" choice. */
class TilesPerRowTest {

    /** Layouts from before the choice existed keep their grid. */
    @Test
    fun theDefaultIsTheGridTesseraAlwaysHad() {
        assertEquals(START_GRID_COLUMNS, LauncherSettings().tilesPerRow.columns)
        assertEquals(LauncherSettings().tilesPerRow, TilesPerRow.fromName(null))
        assertEquals(LauncherSettings().tilesPerRow, TilesPerRow.fromName("unknown"))
    }

    @Test
    fun everyChoiceIsReadBack() {
        for (choice in TilesPerRow.entries) assertEquals(choice, TilesPerRow.fromName(choice.name))
        assertEquals(listOf(4, 6, 8), TilesPerRow.entries.map { it.columns })
    }
}
