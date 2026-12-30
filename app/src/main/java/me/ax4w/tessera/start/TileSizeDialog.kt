// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import kotlin.math.roundToInt
import me.ax4w.tessera.R
import me.ax4w.tessera.tiles.MAX_SPAN_ROWS
import me.ax4w.tessera.tiles.Tile
import me.ax4w.tessera.tiles.TileSpan

/** Lets the user choose a [tile]'s width and height freely, in grid units. */
@Composable
internal fun TileSizeDialog(
    tile: Tile,
    gridColumns: Int,
    onConfirm: (TileSpan) -> Unit,
    onDismiss: () -> Unit,
) {
    var columns by rememberSaveable { mutableIntStateOf(tile.columnsFor(gridColumns)) }
    var rows by rememberSaveable { mutableIntStateOf(tile.rows) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tile_size_title)) },
        text = {
            Column {
                SpanSlider(stringResource(R.string.tile_size_width, columns), columns, gridColumns) { columns = it }
                SpanSlider(stringResource(R.string.tile_size_height, rows), rows, MAX_SPAN_ROWS) { rows = it }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(TileSpan(columns, rows)) }) { Text(stringResource(R.string.tile_size_apply)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.tile_size_cancel)) }
        },
    )
}

@Composable
private fun SpanSlider(label: String, value: Int, max: Int, onChange: (Int) -> Unit) {
    val state = remember(max) {
        SliderState(value = value.toFloat(), steps = (max - 2).coerceAtLeast(0), trackRange = 1f..max.toFloat())
    }
    Column {
        Text(label)
        Slider(
            state = state,
            onValueChange = {
                state.value = it
                onChange(it.roundToInt())
            },
            modifier = Modifier.semantics { contentDescription = label },
        )
    }
}
