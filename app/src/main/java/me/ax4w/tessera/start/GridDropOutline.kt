// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.core.Animatable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import me.ax4w.tessera.tiles.TileCell
import me.ax4w.tessera.tiles.TileSize

/** Only the current cell and the one just left need to fade during a fast drag. */
private const val OUTLINE_COUNT = 2

/** A reusable outline layer. The layer reads cell and opacity, and the tile size determines its shape and dimensions. */
@Stable
internal class GridDropOutline {

    /** The tile size for this outline, or null once it has faded away. */
    var size by mutableStateOf<TileSize?>(null)

    /** The cell where this outline was created. */
    var cell by mutableStateOf(TileCell(0, 0))

    /** Opacity as the target becomes active or fades out. */
    val alpha = Animatable(0f)
}

/**
 * The geometry of a newly selected drop target.
 *
 * @property cell the top-start cell.
 * @property size gives the target its footprint and corner proportions.
 */
private data class OutlineTarget(val cell: TileCell, val size: TileSize)

/** Fades in the new target and fades out the old one in place, including the final release. */
@Composable
internal fun rememberGridDropOutlines(size: TileSize?, cell: () -> TileCell?): List<GridDropOutline> {
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    if (!lifecycleState.isAtLeast(Lifecycle.State.STARTED)) return emptyList()

    val fadeSpec by rememberUpdatedState(MaterialTheme.motionScheme.fastEffectsSpec<Float>())
    val outlines = remember { List(OUTLINE_COUNT) { GridDropOutline() } }
    val currentCell by rememberUpdatedState(cell)
    val currentSize by rememberUpdatedState(size)
    LaunchedEffect(outlines) {
        val fades = arrayOfNulls<Job>(outlines.size)
        var active: Int? = null
        var next = 0
        snapshotFlow {
            val position = currentCell() ?: return@snapshotFlow null
            val outlineSize = currentSize ?: return@snapshotFlow null
            OutlineTarget(position, outlineSize)
        }.collect { target ->
            active?.let { index ->
                val outline = outlines[index]
                fades[index]?.cancel()
                fades[index] = launch {
                    // An interrupted fade-in can still have positive velocity when the finger leaves.
                    outline.alpha.animateTo(0f, fadeSpec, initialVelocity = 0f)
                    outline.size = null
                }
            }

            active = if (target == null) {
                null
            } else {
                val index = next
                next = (next + 1) % outlines.size
                val outline = outlines[index]
                fades[index]?.cancel()
                fades[index] = launch {
                    outline.alpha.snapTo(0f)
                    outline.cell = target.cell
                    outline.size = target.size
                    outline.alpha.animateTo(1f, fadeSpec)
                }
                index
            }
        }
    }
    return outlines
}
