// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

/**
 * How a row of equal columns fills a width exactly, so a scrolling row shows only whole columns.
 *
 * @property count how many columns fit side by side, at least one.
 * @property width each column's width, at least the minimum asked for unless even one doesn't fit.
 */
data class ColumnFit(val count: Int, val width: Float)

/**
 * The most columns at least [minWidth] wide that fit into [available] with [gap] between them, widened
 * to fill it exactly. One column if not even one fits; it then takes the whole width.
 */
fun fitColumns(available: Float, minWidth: Float, gap: Float): ColumnFit {
    val count = ((available + gap) / (minWidth + gap)).toInt().coerceAtLeast(1)
    return ColumnFit(count, (available - gap * (count - 1)) / count)
}
