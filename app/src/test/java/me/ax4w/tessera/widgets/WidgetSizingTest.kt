// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.widgets

import me.ax4w.tessera.tiles.TileSize.FullWidth
import me.ax4w.tessera.tiles.TileSize.FullWidthTall
import me.ax4w.tessera.tiles.TileSize.Large
import me.ax4w.tessera.tiles.TileSize.Medium
import me.ax4w.tessera.tiles.TileSize.Small
import me.ax4w.tessera.tiles.TileSize.Wide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tests for the mapping from widget limits to grid sizes. */
class WidgetSizingTest {

    /** A 411dp wide phone: cells of 56.5dp, 8dp gaps (Medium 121dp, Wide 250dp, FullWidth 379dp). */
    private val grid = GridDp.Typical

    private fun limits(
        minWidth: Float,
        minHeight: Float,
        horizontal: Boolean = false,
        vertical: Boolean = false,
        minResizeWidth: Float = 0f,
        minResizeHeight: Float = 0f,
        maxResizeWidth: Float = 0f,
        maxResizeHeight: Float = 0f,
        targetCellWidth: Int = 0,
        targetCellHeight: Int = 0,
    ) = WidgetLimits(
        minWidth, minHeight, minResizeWidth, minResizeHeight, maxResizeWidth, maxResizeHeight,
        targetCellWidth, targetCellHeight, horizontal, vertical,
    )

    @Test
    fun gridExtentsIncludeGaps() {
        assertEquals(56.5f, grid.widthOf(Small), 0.01f)
        assertEquals(121f, grid.widthOf(Medium), 0.01f)
        assertEquals(250f, grid.widthOf(Wide), 0.01f)
        assertEquals(379f, grid.widthOf(FullWidth), 0.01f)
        assertEquals(121f + 56.5f + 8f, grid.heightOf(FullWidthTall), 0.01f)
    }

    @Test
    fun defaultIsTheSmallestSizeThatFitsTheMinimum() {
        assertEquals(Small, defaultWidgetSize(limits(40f, 40f), grid))
        assertEquals(Medium, defaultWidgetSize(limits(110f, 110f), grid))
        // 250 x 110: four columns are needed, two rows are enough.
        assertEquals(Wide, defaultWidgetSize(limits(250f, 110f), grid))
        assertEquals(FullWidth, defaultWidgetSize(limits(300f, 110f), grid))
    }

    @Test
    fun targetCellsReplaceTheMinimumWhenGiven() {
        // 2 x 2 cells are 110 x 110dp, a medium tile.
        assertEquals(Medium, defaultWidgetSize(limits(40f, 40f, targetCellWidth = 2, targetCellHeight = 2), grid))
        // 4 x 2 cells are 250 x 110dp, a wide tile.
        assertEquals(Wide, defaultWidgetSize(limits(40f, 40f, targetCellWidth = 4, targetCellHeight = 2), grid))
    }

    @Test
    fun nothingBigEnoughGivesTheBiggestSize() {
        assertEquals(FullWidthTall, defaultWidgetSize(limits(2000f, 2000f), grid))
    }

    @Test
    fun narrowPhonesGetWiderTilesForTheSameWidget() {
        val narrow = GridDp(cell = 48f, gap = 8f) // 360dp wide: Wide is only 216dp
        assertEquals(Wide, defaultWidgetSize(limits(200f, 100f), narrow))
        assertEquals(FullWidth, defaultWidgetSize(limits(250f, 100f), narrow))
    }

    @Test
    fun fixedSizeWidgetsAllowOnlyTheirDefault() {
        assertEquals(listOf(Medium), allowedWidgetSizes(limits(110f, 110f), grid))
    }

    @Test
    fun horizontallyResizableWidgetsKeepTheirRows() {
        // A search bar: needs 250dp, one row, may be widened.
        val searchBar = limits(250f, 40f, horizontal = true)
        // No size has a single row, so the default is the smallest that is wide enough: two rows.
        assertEquals(Wide, defaultWidgetSize(searchBar, grid))
        // Large is as wide but has four rows, which this widget cannot take.
        assertEquals(listOf(Wide, FullWidth), allowedWidgetSizes(searchBar, grid))
    }

    @Test
    fun fullyResizableWidgetsAllowEverythingFromTheirResizeMinimum() {
        val allowed = allowedWidgetSizes(
            limits(110f, 110f, horizontal = true, vertical = true, minResizeWidth = 40f, minResizeHeight = 40f),
            grid,
        )
        assertEquals(grid.widgetSizes(), allowed)
    }

    @Test
    fun resizeMinimumIsIgnoredWhenItIsLargerThanTheMinimum() {
        val allowed = allowedWidgetSizes(
            limits(110f, 110f, horizontal = true, vertical = true, minResizeWidth = 500f, minResizeHeight = 500f),
            grid,
        )
        assertTrue(Small !in allowed)
        assertTrue(Medium in allowed)
    }

    @Test
    fun maximumsExcludeBiggerSizes() {
        val allowed = allowedWidgetSizes(
            limits(
                110f, 110f, horizontal = true, vertical = true,
                minResizeWidth = 110f, minResizeHeight = 110f, maxResizeWidth = 260f, maxResizeHeight = 130f,
            ),
            grid,
        )
        // Width <= 260 and height <= 130: medium and wide; large (4 rows) and full width are too big.
        assertEquals(listOf(Medium, Wide), allowed)
    }

    @Test
    fun verticalOnlyResizeKeepsTheColumns() {
        val allowed = allowedWidgetSizes(limits(250f, 110f, vertical = true, minResizeHeight = 110f), grid)
        assertEquals(listOf(Wide, Large), allowed)
    }

    @Test
    fun defaultSizeIsAlwaysAllowedEvenAgainstTheMaximum() {
        // The maximum is below what the minimum needs; the default still stands.
        val allowed = allowedWidgetSizes(
            limits(250f, 110f, horizontal = true, vertical = true, maxResizeWidth = 100f, maxResizeHeight = 100f),
            grid,
        )
        assertTrue(Wide in allowed)
    }

    @Test
    fun allowedSizesAreOrderedByArea() {
        val allowed = allowedWidgetSizes(limits(40f, 40f, horizontal = true, vertical = true), grid)
        val areas = allowed.map { it.columns * it.rows }
        assertEquals(areas.sorted(), areas)
        assertEquals(listOf(Small, Medium, Wide, FullWidth, Large, FullWidthTall), allowed)
    }

    @Test
    fun fourColumnsPreferThreeRowsOverFourWhenBothFit() {
        val narrow = GridDp(cell = 76f, gap = 8f, columns = 4)
        val fixed = limits(minWidth = 300f, minHeight = 200f)
        assertEquals(FullWidthTall, defaultWidgetSize(fixed, narrow))
        assertEquals(listOf(FullWidthTall), allowedWidgetSizes(fixed, narrow))
        assertEquals(listOf(FullWidthTall, Large), allowedWidgetSizes(fixed.copy(resizeVertical = true), narrow))
        assertEquals(Large, defaultWidgetSize(fixed.copy(minHeight = 400f), narrow))
    }

    @Test
    fun closestWidgetSizeUsesTheCurrentWidthOfAFullRow() {
        val choices = listOf(Medium, FullWidthTall)
        assertEquals(FullWidthTall, closestAllowedSize(Wide, choices, columns = 4))
        assertEquals(Medium, closestAllowedSize(Wide, choices, columns = 8))
    }

    @Test
    fun closestAllowedSizeKeepsAFittingSize() {
        assertEquals(Medium, closestAllowedSize(Medium, listOf(Medium, Wide)))
    }

    @Test
    fun closestAllowedSizePicksTheNearestByColumnsAndRows() {
        assertEquals(Wide, closestAllowedSize(Medium, listOf(Wide, FullWidth)))
        assertEquals(Medium, closestAllowedSize(Small, listOf(Medium, Large)))
        assertEquals(Large, closestAllowedSize(FullWidthTall, listOf(Medium, Large)))
    }

    @Test
    fun nextWidgetSizeCyclesThroughAllowedSizes() {
        val allowed = listOf(Medium, Wide, FullWidth)
        assertEquals(Wide, nextWidgetSize(Medium, allowed))
        assertEquals(FullWidth, nextWidgetSize(Wide, allowed))
        assertEquals(Medium, nextWidgetSize(FullWidth, allowed))
    }

    @Test
    fun nextWidgetSizeOfASingleChoiceStaysAndOfAStrangerStartsOver() {
        assertEquals(Medium, nextWidgetSize(Medium, listOf(Medium)))
        assertEquals(Wide, nextWidgetSize(Large, listOf(Wide, FullWidth)))
        assertEquals(Large, nextWidgetSize(Large, emptyList()))
    }

    @Test
    fun `the platform's padding is added back to the size it is told`() {
        assertEquals(266f to 137f, platformWidgetSizeDp(250f, 121f, paddingWidthDp = 16f, paddingHeightDp = 16f))
    }

    @Test
    fun `no padding leaves the size alone`() {
        assertEquals(250f to 121f, platformWidgetSizeDp(250f, 121f, paddingWidthDp = 0f, paddingHeightDp = -2f))
    }
}
