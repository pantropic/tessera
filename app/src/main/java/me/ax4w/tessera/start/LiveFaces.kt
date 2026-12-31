// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import me.ax4w.tessera.live.CalendarFace
import me.ax4w.tessera.live.ClockFace
import me.ax4w.tessera.live.DeviceFace
import me.ax4w.tessera.live.FRESH_MESSAGE_MILLIS
import me.ax4w.tessera.live.FaceStack
import me.ax4w.tessera.live.MediaFace
import me.ax4w.tessera.live.NotificationBadge
import me.ax4w.tessera.live.NotificationFace
import me.ax4w.tessera.live.NotificationListFace
import me.ax4w.tessera.live.PhotoFace
import me.ax4w.tessera.live.ProgressFace
import me.ax4w.tessera.live.ScreenTimeFace
import me.ax4w.tessera.live.TileFace
import me.ax4w.tessera.live.WeatherFace
import me.ax4w.tessera.live.faceDwellMillis
import me.ax4w.tessera.live.faceStartDelayMillis
import me.ax4w.tessera.live.newMessageSlot
import me.ax4w.tessera.live.nextFaceSlot
import me.ax4w.tessera.motion.ExpressiveEffect
import me.ax4w.tessera.motion.expressiveIntensity
import me.ax4w.tessera.motion.faceEnterScale
import me.ax4w.tessera.motion.spring
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.ui.rememberReducedMotion

/** Fraction of a face's height it slides while changing: a gentle nudge, not a swipe. */
private const val SLIDE_FRACTION = 6

/**
 * Which face a cycling tile shows: the front one (the icon, or the stack's resting face, identified
 * by its key) or one of the cycling faces by [index] (0 is the front). Changing the front face
 * (a cover appears on the icon) counts as a new target and so animates.
 */
private data class FaceSlot(val frontKey: String?, val index: Int)

/**
 * A tile's face stack: the [front] face (icon and label) or the [stack]'s resting face, and after
 * it the stack's cycling faces, taking turns with a cross-fade and a gentle vertical slide on the
 * Material motion scheme. When the resting face comes or goes, front and resting face cross-fade.
 *
 * The cycle runs only while the launcher is visible (lifecycle at least started) and while the
 * tile is not [paused] by edit mode; paused shows the front face. Each tile keeps its own rhythm
 * derived from [tileId], so tiles don't flip in sync. With animations turned off nothing cycles and
 * the front face stays up. Without live faces only [front] shows.
 *
 * Under expressive motion ([ExpressiveEffect.LiveTiles]) an incoming face pops in, growing from a
 * little smaller on a bouncy spring, and [onFaceChanging] lets the tile grow while one face gives way
 * to the next: the tile rests at its own size while a face is shown.
 *
 * @param tileId the tile's stable id, which seeds the timing.
 * @param stack the tile's live faces, arranged by [FaceStack.of].
 * @param paused whether cycling is suspended and the front face shown.
 * @param front draws the icon face, shown when the stack has no resting face.
 * @param onFaceChanging told whether a face change is animating (true) or a face rests (false); never
 *   true while [paused], so entering edit mode doesn't grow the tile.
 * @param face draws one live face, resting or cycling.
 */
// Each face is composed for its own AnimatedContent target, so no slot state needs to move between branches.
@Suppress("ktlint:compose:content-slot-reused")
@Composable
internal fun CyclingFaces(
    tileId: String,
    stack: FaceStack,
    paused: Boolean,
    front: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onFaceChanging: (Boolean) -> Unit = {},
    face: @Composable (TileFace) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val bounce = expressiveIntensity(ExpressiveEffect.LiveTiles)
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val reducedMotion = rememberReducedMotion()
    val faceCount = stack.cycling.size
    var slot by remember { mutableIntStateOf(0) }
    var shownUntil by remember { mutableLongStateOf(System.currentTimeMillis() - FRESH_MESSAGE_MILLIS) }
    val newestMessage = newMessageSlot(stack.cycling, 0)?.second

    LaunchedEffect(tileId, faceCount, paused, reducedMotion, newestMessage) {
        when {
            paused || reducedMotion || faceCount == 0 -> slot = 0
            else -> lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                // A new message shows at once; anything else waits for the tile's own rhythm.
                val arrived = newMessageSlot(stack.cycling, shownUntil)
                if (arrived == null) {
                    delay(faceStartDelayMillis(tileId))
                } else {
                    slot = arrived.first
                    shownUntil = arrived.second
                    delay(faceDwellMillis(tileId))
                }
                while (true) {
                    slot = nextFaceSlot(slot, faceCount)
                    delay(faceDwellMillis(tileId))
                }
            }
        }
    }

    // The list may shrink between a recomposition and the effect above resetting the slot.
    val shown = if (slot > faceCount) 0 else slot
    val transition = updateTransition(FaceSlot(stack.resting?.key, shown), label = "tile-face")
    val changing = transition.isRunning && !paused
    val currentOnFaceChanging by rememberUpdatedState(onFaceChanging)
    LaunchedEffect(changing) { currentOnFaceChanging(changing) }
    transition.AnimatedContent(
        modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val enter = if (bounce == null) {
                fadeIn(motion.defaultEffectsSpec()) + slideInVertically(motion.defaultSpatialSpec()) { it / SLIDE_FRACTION }
            } else {
                fadeIn(motion.defaultEffectsSpec()) +
                    slideInVertically(bounce.spring()) { it / SLIDE_FRACTION } +
                    scaleIn(bounce.spring(), initialScale = faceEnterScale(bounce))
            }
            enter togetherWith
                (fadeOut(motion.fastEffectsSpec()) + slideOutVertically(motion.fastSpatialSpec()) { -it / SLIDE_FRACTION }) using
                SizeTransform(clip = false)
        },
    ) { target ->
        when {
            target.index > 0 -> stack.cycling.getOrNull(target.index - 1)?.let { face(it) }
            target.frontKey == null -> front()
            else -> stack.resting?.takeIf { it.key == target.frontKey }?.let { face(it) }
        }
    }
}

/**
 * Confines a live face to the area its tile's shape allows (see [faceContentBounds]). The bounds
 * are read during layout, so a morphing shape moves the face along without recomposing it.
 *
 * @param frame the shape's current [TileFaceFrame].
 * @param padding inset from the tile's edge on rounded squares.
 * @param bottomReserve height kept free at the bottom, for the tile's shortcut buttons.
 */
internal fun Modifier.faceBounds(
    frame: () -> TileFaceFrame,
    padding: Dp,
    bottomReserve: Dp = 0.dp,
): Modifier = layout { measurable, constraints ->
    val tile = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
    val bounds = faceContentBounds(tile, frame(), padding.toPx(), bottomReserve.toPx())
    val placeable = measurable.measure(
        Constraints.fixed(bounds.width.roundToInt().coerceAtLeast(0), bounds.height.roundToInt().coerceAtLeast(0)),
    )
    layout(constraints.maxWidth, constraints.maxHeight) {
        placeable.placeRelative(bounds.left.roundToInt(), bounds.top.roundToInt())
    }
}

/**
 * Draws one live face: inside the tile's safe area, except for a media cover, which fills the
 * whole tile because the tile's shape already clips it.
 *
 * @param tile the tile whose size and shape determine the face layout.
 * @param frame the shape's current [TileFaceFrame].
 * @param photoCursor the tile's slideshow position, for a [PhotoFace].
 * @param bottomReserve height text faces leave free at the bottom, for the tile's shortcut or media buttons.
 */
@Composable
internal fun LiveFaceContent(
    face: TileFace,
    tile: StartTileUi,
    frame: () -> TileFaceFrame,
    photoCursor: PhotoCursor,
    bottomReserve: Dp = 0.dp,
) {
    val size = tile.tile.size
    val inFrame = Modifier.fillMaxSize().faceBounds(frame, StartDimens.FacePadding, bottomReserve)
    val textInFrame = Modifier.fillMaxSize().faceBounds(frame, StartDimens.LabelPadding, bottomReserve)
    when (face) {
        is PhotoFace -> PhotoFaceContent(face, photoCursor, Modifier.fillMaxSize())
        is WeatherFace -> WeatherFaceContent(face, size, Modifier.fillMaxSize().faceBounds(frame, StartDimens.FacePadding))
        is ClockFace -> ClockFaceContent(
            face, size, inFrame,
            contentScale = tile.clockContentScale,
        )
        // Previews never show on small tiles, so they get the same inset as the tile's name.
        is NotificationFace -> if (face.picture != null) {
            PictureNotificationContent(face, size, frame, bottomReserve, Modifier.fillMaxSize())
        } else {
            NotificationFaceContent(face, size, frame, textInFrame)
        }
        is NotificationListFace -> NotificationListContent(face, size, textInFrame)
        is ProgressFace -> ProgressFaceContent(face, size, textInFrame)
        is CalendarFace -> CalendarFaceContent(face, size, inFrame)
        is DeviceFace -> DeviceFaceContent(face, inFrame)
        is ScreenTimeFace -> ScreenTimeFaceContent(face.minutes, inFrame)
        is MediaFace -> MediaFaceContent(face, (tile.tile.kind as? TileKind.App)?.app, frame, Modifier.fillMaxSize(), bottomReserve)
        is NotificationBadge -> Unit // Drawn on the front face by TileContent, never as a face of its own.
    }
}
