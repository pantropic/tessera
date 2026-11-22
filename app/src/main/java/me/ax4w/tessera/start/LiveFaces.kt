// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import me.ax4w.tessera.live.PhotoFace
import me.ax4w.tessera.live.TileFace
import me.ax4w.tessera.live.WeatherFace
import me.ax4w.tessera.live.faceDwellMillis
import me.ax4w.tessera.live.faceStartDelayMillis
import me.ax4w.tessera.live.nextFaceSlot
import me.ax4w.tessera.tiles.TileSize
import me.ax4w.tessera.ui.rememberReducedMotion

/** Fraction of a face's height it slides while changing: a gentle nudge, not a swipe. */
private const val SLIDE_FRACTION = 6

/**
 * A tile's face stack: the [front] face (icon and label) and, after it, the tile's live [faces],
 * taking turns with a cross-fade and a gentle vertical slide on the Material motion scheme.
 *
 * The cycle runs only while the launcher is visible (lifecycle at least started) and while the
 * tile is not [paused] by edit mode; paused shows the front face. Each tile keeps its own rhythm
 * derived from [tileId], so tiles don't flip in sync. With animations turned off nothing cycles and
 * the front face stays up. Without live faces only [front] shows.
 *
 * @param tileId the tile's stable id, which seeds the timing.
 * @param faces the live faces in the order they follow the front face.
 * @param paused whether cycling is suspended and the front face shown.
 * @param front draws the front face.
 * @param face draws one live face.
 */
@Composable
internal fun CyclingFaces(
    tileId: String,
    faces: List<TileFace>,
    paused: Boolean,
    modifier: Modifier = Modifier,
    front: @Composable () -> Unit,
    face: @Composable (TileFace) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reducedMotion = rememberReducedMotion()
    val faceCount = faces.size
    var slot by remember { mutableIntStateOf(0) }

    LaunchedEffect(tileId, faceCount, paused, reducedMotion) {
        when {
            paused || reducedMotion || faceCount == 0 -> slot = 0
            else -> lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                delay(faceStartDelayMillis(tileId))
                while (true) {
                    slot = nextFaceSlot(slot, faceCount)
                    delay(faceDwellMillis(tileId))
                }
            }
        }
    }

    // The list may shrink between a recomposition and the effect above resetting the slot.
    val shown = if (slot > faceCount) 0 else slot
    AnimatedContent(
        targetState = shown,
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            (fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it / SLIDE_FRACTION }) togetherWith
                (fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { -it / SLIDE_FRACTION }) using
                SizeTransform(clip = false)
        },
        label = "tile-face",
    ) { target ->
        if (target == 0) front() else faces.getOrNull(target - 1)?.let { face(it) }
    }
}

/**
 * Confines a live face to the area its tile's shape allows (see [faceContentBounds]). The bounds
 * are read during layout, so a morphing shape moves the face along without recomposing it.
 *
 * @param frame the shape's current [TileFaceFrame].
 * @param padding inset from the tile's edge on rounded squares.
 */
internal fun Modifier.faceBounds(frame: () -> TileFaceFrame, padding: Dp): Modifier = layout { measurable, constraints ->
    val tile = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
    val bounds = faceContentBounds(tile, frame(), padding.toPx())
    val placeable = measurable.measure(
        Constraints.fixed(bounds.width.roundToInt().coerceAtLeast(0), bounds.height.roundToInt().coerceAtLeast(0)),
    )
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.placeRelative(bounds.left.roundToInt(), bounds.top.roundToInt())
    }
}

/**
 * Draws one live face inside the tile's safe area.
 *
 * @param size the tile's size class, which picks the face's arrangement.
 * @param frame the shape's current [TileFaceFrame].
 * @param photoCursor the tile's slideshow position, for a [PhotoFace].
 */
@Composable
internal fun LiveFaceContent(face: TileFace, size: TileSize, frame: () -> TileFaceFrame, photoCursor: PhotoCursor) {
    when (face) {
        is PhotoFace -> PhotoFaceContent(face, photoCursor, Modifier.fillMaxSize())
        is WeatherFace -> WeatherFaceContent(face, size, Modifier.fillMaxSize().faceBounds(frame, StartDimens.FacePadding))
    }
}
