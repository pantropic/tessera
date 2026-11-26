// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Shape
import androidx.graphics.shapes.Morph
import me.ax4w.tessera.motion.MotionIntensity
import me.ax4w.tessera.motion.springOr

/**
 * A tile outline that morphs between [TileShapeGeometry]s.
 *
 * While settled, [shape] is the target's cached shape. A change starts a [Morph] from the current
 * outline to the new target and springs its progress from 0 to 1. If a morph is interrupted, the
 * outline it currently shows is sampled into a dense polygon (see [outlinePolygonAt]) and the next
 * morph starts from that, so the tile continues from exactly what is on screen instead of jumping.
 * Only the progress velocity restarts from rest.
 */
@Stable
internal class TileShapeMorph(initial: TileShapeGeometry) {

    /** The geometry being morphed to, or shown when settled. */
    private var target = initial

    /** The morph in progress, or null when settled on [target]. */
    private var morph: Morph? by mutableStateOf(null)

    /** Progress of [morph]; may overshoot 1 with bouncy springs. */
    private val progress = Animatable(0f)

    /** The target's cached shape, shown while no morph runs. */
    private var settledShape by mutableStateOf(initial.shape)

    /**
     * The outline to draw right now: a frame of the running morph, or the settled shape. Reads
     * animation state, so read it in a layer or draw block to update without recomposition.
     */
    val shape: Shape get() = morph?.let { MorphShape(it, progress.value) } ?: settledShape

    /** Morphs to [next] with [spec]; returns when the morph completes. Cancelling leaves it mid-way. */
    suspend fun animateTo(next: TileShapeGeometry, spec: FiniteAnimationSpec<Float>) {
        val running = morph
        if (running == null && next === target) return
        val from = running?.outlinePolygonAt(progress.value) ?: target.polygon
        target = next
        if (from == next.polygon) {
            settle()
            return
        }
        progress.snapTo(0f)
        morph = Morph(from, next.polygon)
        progress.animateTo(1f, spec)
        settle()
    }

    /** Ends any morph and shows the target's cached shape. */
    private fun settle() {
        morph = null
        settledShape = target.shape
    }
}

/**
 * Remembers a [TileShapeMorph] that morphs to [target] whenever it changes, with the theme's
 * default spatial spring, or [bounce]'s bouncier one under expressive motion.
 */
@Composable
internal fun rememberTileShapeMorph(target: TileShapeGeometry, bounce: MotionIntensity? = null): TileShapeMorph {
    val morph = remember { TileShapeMorph(target) }
    val spec = bounce.springOr(MaterialTheme.motionScheme.defaultSpatialSpec<Float>())
    LaunchedEffect(target) { morph.animateTo(target, spec) }
    return morph
}
