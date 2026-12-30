// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.widgets

import kotlin.math.abs
import me.ax4w.tessera.tiles.MAX_SPAN_ROWS
import me.ax4w.tessera.tiles.START_GRID_COLUMNS
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.tiles.TileSpan

/**
 * The size limits a widget provider declares, in dp (0 means "not set"). A plain copy of the
 * relevant [android.appwidget.AppWidgetProviderInfo] fields, so the mapping to grid sizes is pure
 * and testable.
 *
 * @property minWidth width the widget needs at its default size.
 * @property minHeight height the widget needs at its default size.
 * @property minResizeWidth smallest width the widget can be resized to; 0 means [minWidth].
 * @property minResizeHeight smallest height the widget can be resized to; 0 means [minHeight].
 * @property maxResizeWidth widest the widget can be resized to; 0 means no limit.
 * @property maxResizeHeight tallest the widget can be resized to; 0 means no limit.
 * @property targetCellWidth default width in launcher cells (Android 12); 0 means use [minWidth].
 * @property targetCellHeight default height in launcher cells (Android 12); 0 means use [minHeight].
 * @property resizeHorizontal whether the user may change the width.
 * @property resizeVertical whether the user may change the height.
 */
data class WidgetLimits(
    val minWidth: Float,
    val minHeight: Float,
    val minResizeWidth: Float = 0f,
    val minResizeHeight: Float = 0f,
    val maxResizeWidth: Float = 0f,
    val maxResizeHeight: Float = 0f,
    val targetCellWidth: Int = 0,
    val targetCellHeight: Int = 0,
    val resizeHorizontal: Boolean = false,
    val resizeVertical: Boolean = false,
)

/**
 * The start grid's cell metrics in dp: what turns a [TileSize] into the real size a widget gets.
 *
 * @property cell side of one grid cell.
 * @property gap space between neighboring cells.
 * @property columns number of cells across the grid.
 */
data class GridDp(val cell: Float, val gap: Float, val columns: Int = START_GRID_COLUMNS) {

    /** Length covered by [span] cells, including the gaps between them. */
    fun extent(span: Int): Float = if (span <= 0) 0f else span * cell + (span - 1) * gap

    /** Width of a tile of [size], in dp. */
    fun widthOf(size: TileSize): Float = extent(size.columnsFor(columns))

    /** Height of a tile of [size], in dp. */
    fun heightOf(size: TileSize): Float = extent(size.rows)

    companion object {
        /** A typical phone (about 411dp wide), used until the real grid has been measured. */
        val Typical = GridDp(cell = 56.5f, gap = 8f)
    }
}

/** Dp a launcher cell is conventionally worth; `targetCellWidth` is converted with `70n - 30`. */
private const val CELL_DP = 70f

/** Dp subtracted from the cell total in the conventional cell-to-dp conversion. */
private const val CELL_MARGIN_DP = 30f

/** Rounding slack, in dp: a size may be this much short of a minimum and still count as fitting. */
private const val TOLERANCE_DP = 1f

/** Area in cells, including the actual width of widgets that span the grid. */
private fun TileSize.area(columns: Int): Int = columnsFor(columns) * rows

/** Every size a widget slot may take on this grid, smallest first; the order of the resize cycle. */
internal fun GridDp.widgetSizes(): List<TileSize> =
    TileSize.entries.sortedBy { it.area(columns) }

/**
 * The size a widget gets by default: the smallest grid size that is at least as big as what the
 * provider asks for ([WidgetLimits.targetCellWidth] converted to dp, else [WidgetLimits.minWidth],
 * and likewise for the height). If nothing is big enough, the biggest size.
 */
fun defaultWidgetSize(limits: WidgetLimits, grid: GridDp): TileSize {
    val wantedWidth = cellsToDp(limits.targetCellWidth, limits.minWidth)
    val wantedHeight = cellsToDp(limits.targetCellHeight, limits.minHeight)
    val sizes = grid.widgetSizes()
    return sizes.firstOrNull { size ->
        grid.widthOf(size) + TOLERANCE_DP >= wantedWidth && grid.heightOf(size) + TOLERANCE_DP >= wantedHeight
    } ?: sizes.last()
}

/** Widgets start at least this many grid cells each way: a single cell is too small for a label under an icon. */
private const val MIN_DEFAULT_WIDGET_CELLS = 2

/** The footprint a widget gets when it is added: enough grid cells for what its provider asks for. */
fun defaultWidgetSpan(limits: WidgetLimits, grid: GridDp): TileSpan {
    fun cells(wanted: Float, most: Int): Int =
        ((MIN_DEFAULT_WIDGET_CELLS..most).firstOrNull { grid.extent(it) + TOLERANCE_DP >= wanted } ?: most)
    return TileSpan(
        columns = cells(cellsToDp(limits.targetCellWidth, limits.minWidth), grid.columns),
        rows = cells(cellsToDp(limits.targetCellHeight, limits.minHeight), MAX_SPAN_ROWS),
    )
}

/** [cells] launcher cells in dp, or [fallback] when the provider gave no cell count. */
private fun cellsToDp(cells: Int, fallback: Float): Float =
    if (cells > 0) CELL_DP * cells - CELL_MARGIN_DP else fallback

/**
 * The sizes a widget may be given, smallest first.
 *
 * An axis the widget can be resized on accepts every size whose extent is at least the smaller of
 * [WidgetLimits.minWidth] and its resize minimum, and at most the resize maximum (when set). An
 * axis it cannot be resized on keeps the span of the [defaultWidgetSize]. The default size is
 * always allowed, so the result is never empty.
 */
fun allowedWidgetSizes(limits: WidgetLimits, grid: GridDp): List<TileSize> {
    val default = defaultWidgetSize(limits, grid)
    val minWidth = effectiveMin(limits.minWidth, limits.minResizeWidth)
    val minHeight = effectiveMin(limits.minHeight, limits.minResizeHeight)
    return grid.widgetSizes().filter { size ->
        if (size == default) return@filter true
        val widthFits = if (limits.resizeHorizontal) {
            grid.widthOf(size).fitsBetween(minWidth, limits.maxResizeWidth)
        } else {
            grid.widthOf(size) == grid.widthOf(default)
        }
        val heightFits = if (limits.resizeVertical) {
            grid.heightOf(size).fitsBetween(minHeight, limits.maxResizeHeight)
        } else {
            size.rows == default.rows
        }
        widthFits && heightFits
    }
}

/** The smallest extent the widget accepts on an axis: its resize minimum if that is below [min]. */
private fun effectiveMin(min: Float, minResize: Float): Float =
    if (minResize > 0f && minResize < min) minResize else min

/** Whether this extent is at least [min] and, when [max] is positive and not below [min], at most [max]. */
private fun Float.fitsBetween(min: Float, max: Float): Boolean =
    this + TOLERANCE_DP >= min && (max <= 0f || max < min || this <= max + TOLERANCE_DP)

/**
 * The size to give a widget that was just put into a slot of size [current]: [current] if the
 * widget allows it, otherwise the allowed size closest to it (by columns and rows, then area).
 */
fun closestAllowedSize(current: TileSize, allowed: List<TileSize>, columns: Int = START_GRID_COLUMNS): TileSize {
    if (current in allowed) return current
    return allowed.minWithOrNull(
        compareBy<TileSize> { abs(it.columnsFor(columns) - current.columnsFor(columns)) + abs(it.rows - current.rows) }
            .thenBy { abs(it.area(columns) - current.area(columns)) }
            .thenBy { it.area(columns) },
    ) ?: current
}

/**
 * The size after [current] in the resize cycle of a widget, wrapping around. A [current] that is
 * not among [allowed] (it was resized under other limits) moves to the first allowed size.
 */
fun nextWidgetSize(current: TileSize, allowed: List<TileSize>): TileSize {
    val index = allowed.indexOf(current)
    return when {
        allowed.isEmpty() -> current
        index < 0 -> allowed.first()
        else -> allowed[(index + 1) % allowed.size]
    }
}

/**
 * The size to hand the platform for a widget that really is [widthDp] by [heightDp] dp large.
 * `AppWidgetHostView.updateAppWidgetSize` takes the platform's default widget padding off every
 * size, even from a view that has no padding, so it is added back here: [paddingWidthDp] and
 * [paddingHeightDp] are that padding's total across and down. The widget then lays itself out for
 * the whole slot.
 */
fun platformWidgetSizeDp(widthDp: Float, heightDp: Float, paddingWidthDp: Float, paddingHeightDp: Float): Pair<Float, Float> =
    widthDp + paddingWidthDp.coerceAtLeast(0f) to heightDp + paddingHeightDp.coerceAtLeast(0f)
