// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.Rect
import android.graphics.RectF
import android.os.UserManager
import android.view.SurfaceControl
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.view.ViewTreeObserver
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import me.ax4w.tessera.home.ClosingAppRelay
import me.ax4w.tessera.home.GestureNavContract
import me.ax4w.tessera.motion.GridArea
import me.ax4w.tessera.ui.LaunchAnchor

/** Longest wait for the system to report its closing animation finished before the tile shows again. */
private const val FINISH_TIMEOUT_MS = 1_500L

/**
 * Where each tile on screen is, by tile id, and what it looks like, so a closing app can land on its
 * tile. Tiles register while they are in the composition ([RegisterTileAnchor]).
 */
@Stable
internal class TileAnchors {
    private class Entry(val anchor: LaunchAnchor, val picture: GraphicsLayer?)

    private val entries = mutableMapOf<String, Entry>()

    /** The tile the system's closing animation is drawing for now; the grid hides it meanwhile. */
    var hiddenTileId by mutableStateOf<String?>(null)

    /** Starts tracking tile [tileId]'s position ([anchor]) and, if recorded, its [picture]. */
    fun register(tileId: String, anchor: LaunchAnchor, picture: GraphicsLayer?) {
        entries[tileId] = Entry(anchor, picture)
    }

    /** Stops tracking [anchor], unless another composition of the same tile took its place meanwhile. */
    fun unregister(tileId: String, anchor: LaunchAnchor) {
        if (entries[tileId]?.anchor === anchor) entries.remove(tileId)
    }

    /**
     * Tile [tileId]'s bounds in window pixels, or null if it is not laid out. Not clipped to the window:
     * while the app list shows, the start page and its tiles are off to the left.
     */
    fun boundsOf(tileId: String): Rect? {
        val coordinates = entries[tileId]?.anchor?.coordinates?.takeIf { it.isAttached } ?: return null
        val topLeft = coordinates.positionInWindow()
        val left = topLeft.x.roundToInt()
        val top = topLeft.y.roundToInt()
        return Rect(left, top, left + coordinates.size.width, top + coordinates.size.height)
    }

    /** Tile [tileId]'s last drawn picture, or null if it is not recorded. */
    fun pictureOf(tileId: String): GraphicsLayer? = entries[tileId]?.picture

    /** The start page's place, kept by [trackStartPage]. */
    var page: LayoutCoordinates? = null

    /** How far right of the window's left edge the start page is now (negative while the app list shows). */
    fun pageLeft(): Int = page?.takeIf { it.isAttached }?.positionInWindow()?.x?.roundToInt() ?: 0
}

/** Tracks the start page's place in [anchors], so [TileAnchors.pageLeft] knows how far the pager moved it. */
internal fun Modifier.trackStartPage(anchors: TileAnchors): Modifier = onPlaced { anchors.page = it }

/** Keeps tile [tileId]'s [anchor] and [picture] in [anchors] for as long as the tile is shown. */
@Composable
internal fun RegisterTileAnchor(anchors: TileAnchors, tileId: String, anchor: LaunchAnchor, picture: GraphicsLayer?) {
    DisposableEffect(anchors, tileId, anchor, picture) {
        anchors.register(tileId, anchor, picture)
        onDispose { anchors.unregister(tileId, anchor) }
    }
}

/** Draws as usual and keeps a copy of every frame in [picture], for the surface a closing app lands on. */
internal fun Modifier.recordInto(picture: GraphicsLayer): Modifier = drawWithContent {
    picture.record { this@drawWithContent.drawContent() }
    drawLayer(picture)
}

/**
 * Answers the system's question where the app being swiped away should go, on the spot, while
 * [enabled]: with its tile, or the folder holding it ([closeTargetTileId]). The home reset (scroll to
 * top, back to the start page) only lands in the next frame, so the tile's place is worked out as it
 * will be then. The tile hides while a surface showing it flies in from the app's window, and shows again
 * when the system is done, or as soon as the start screen moves (a swipe to the app list, a scroll, an
 * opened folder), since the surface would stay behind. Stays silent when the app has no tile, the tile won't be wholly on screen or
 * isn't recorded, a folder is open, or the screen changed while the app was open ([isLaidOutFor]); the
 * system then plays its usual animation.
 *
 * @param tiles the grid's tiles, in order.
 * @param scroll how far the start screen is scrolled now, in pixels; the reset takes it back to 0.
 * @param pageProgress how far the pager has moved to the app list, from 0 to 1; the reset takes it back to 0.
 * @param onClosingInto told the cells of the tile an app is about to close into, so the start screen's
 *   returning tiles can spread out from it.
 */
@Composable
internal fun CloseIntoTileHandler(
    closingApps: ClosingAppRelay,
    enabled: Boolean,
    tiles: List<StartTileUi>,
    folderOpen: Boolean,
    scroll: () -> Int,
    pageProgress: () -> Float,
    anchors: TileAnchors,
    onClosingInto: (GridArea) -> Unit,
) {
    val view = LocalView.current
    val userManager = LocalContext.current.getSystemService(UserManager::class.java)
    val scope = rememberCoroutineScope()
    val currentEnabled by rememberUpdatedState(enabled)
    val currentTiles by rememberUpdatedState(tiles)
    val currentFolderOpen by rememberUpdatedState(folderOpen)
    val currentScroll by rememberUpdatedState(scroll)
    val currentPageProgress by rememberUpdatedState(pageProgress)
    val currentOnClosingInto by rememberUpdatedState(onClosingInto)
    DisposableEffect(closingApps, view, anchors) {
        val windowManager = view.context.getSystemService(WindowManager::class.java)
        val handler: (GestureNavContract) -> Unit = handler@{ contract ->
            if (!currentEnabled || currentFolderOpen) return@handler
            val laidOut = view.rootView
            val windowBounds = windowManager.currentWindowMetrics.bounds
            if (!isLaidOutFor(laidOut.width, laidOut.height, windowBounds.width(), windowBounds.height())) return@handler
            val tileId = closeTargetTileId(
                tiles = currentTiles.map { it.tile },
                packageName = contract.component.packageName,
                className = contract.component.className,
                userSerial = userManager.getSerialNumberForUser(contract.user),
            ) ?: return@handler
            val now = anchors.boundsOf(tileId) ?: return@handler
            val picture = anchors.pictureOf(tileId) ?: return@handler
            // After the reset the start page sits at the window's left edge, scrolled to the top.
            val atHome = Rect(now).apply { offset(-anchors.pageLeft(), currentScroll()) }
            val window = view.rootView
            val content = window.findViewById<FrameLayout>(android.R.id.content) ?: return@handler
            val onWindow = isWhollyOnScreen(
                atHome.left.toFloat(), atHome.top.toFloat(), atHome.right.toFloat(), atHome.bottom.toFloat(),
                window.width.toFloat(), window.height.toFloat(),
            )
            if (onWindow) {
                currentTiles.firstOrNull { it.tile.id == tileId }?.let { currentOnClosingInto(it.placement.area()) }
                val finished = closeInto(contract, view, content, atHome, picture, anchors, tileId) {
                    awaitLeavingHome { isAtHomePosition(currentPageProgress(), currentScroll()) && !currentFolderOpen }
                }
                scope.launch { finished() }
            }
        }
        closingApps.handler = handler
        onDispose { if (closingApps.handler === handler) closingApps.handler = null }
    }
}

/**
 * Waits until the start screen leaves its home position ([atHome], read from snapshot state). The home
 * reset may still be on its way there, so it has to arrive first.
 */
private suspend fun awaitLeavingHome(atHome: () -> Boolean) {
    snapshotFlow(atHome).dropWhile { !it }.first { !it }
}

/**
 * Shows [picture] in a surface over the tile's place at [bounds] (window pixels), hides the tile, and
 * hands the surface and the tile's screen position to the system, all at once. Returns the rest: waiting
 * until the system's animation is over, [tileMoves] returns (the tile is about to move away from under the
 * surface, which can't follow it while the system animates it), or [FINISH_TIMEOUT_MS] so a system that never says so can't
 * leave the tile hidden, then undoing it all.
 */
private fun closeInto(
    contract: GestureNavContract,
    view: View,
    content: ViewGroup,
    bounds: Rect,
    picture: GraphicsLayer,
    anchors: TileAnchors,
    tileId: String,
    tileMoves: suspend () -> Unit,
): suspend () -> Unit {
    val finished = CompletableDeferred<Unit>()
    val onScreen = RectF(bounds).apply {
        // The system wants screen pixels; the launcher's window covers the screen, but not in split screen.
        val screen = IntArray(2).also(view::getLocationOnScreen)
        val window = IntArray(2).also(view::getLocationInWindow)
        offset((screen[0] - window[0]).toFloat(), (screen[1] - window[1]).toFloat())
    }
    // Aim at the tile right away; the surface follows as soon as it exists.
    contract.sendEndPosition(onScreen, null) { finished.complete(Unit) }
    val surface = TileSurface(view.context, picture, bounds.width(), bounds.height()) { control ->
        contract.sendEndPosition(onScreen, control) { finished.complete(Unit) }
    }
    val origin = IntArray(2).also(content::getLocationInWindow)
    content.addView(
        surface.view,
        FrameLayout.LayoutParams(bounds.width(), bounds.height()).apply {
            leftMargin = bounds.left - origin[0]
            topMargin = bounds.top - origin[1]
        },
    )
    anchors.hiddenTileId = tileId
    return {
        try {
            withTimeoutOrNull(FINISH_TIMEOUT_MS) {
                coroutineScope {
                    val watch = launch {
                        tileMoves()
                        finished.complete(Unit)
                    }
                    finished.await()
                    watch.cancel()
                }
            }
        } finally {
            if (anchors.hiddenTileId == tileId) anchors.hiddenTileId = null
            // The tile is drawn again in the next frame; removing the surface only then avoids a blink.
            content.postOnAnimation { content.removeView(surface.view) }
        }
    }
}

/**
 * A surface over a tile showing the tile ([picture], [width] by [height] pixels), above the launcher's
 * window so the system can scale it in from the closing app. Hands its surface to [onCreated] once it exists.
 *
 * The tile may still change while the app flies in: colors from music and covers catch up only once the
 * launcher is visible again. So the surface is drawn again after every frame the launcher draws, which is
 * when the (hidden) tile's picture is up to date.
 */
private class TileSurface(
    context: Context,
    private val picture: GraphicsLayer,
    private val width: Int,
    private val height: Int,
    private val onCreated: (SurfaceControl) -> Unit,
) : SurfaceHolder.Callback2 {
    private val density = Density(context)

    /** Whether there is a surface to draw on; asking a view without one for its canvas blocks for a while. */
    private var hasSurface = false

    /** Whether [redraw] is on its way, so several draws of a frame ask for it once. */
    private var redrawPosted = false

    private val redraw = Runnable {
        redrawPosted = false
        if (hasSurface) draw(view.holder)
    }

    /** Called just before the launcher draws; the tile's picture is only brought up to date while it does. */
    private val beforeLauncherDraws = ViewTreeObserver.OnDrawListener {
        if (hasSurface && !redrawPosted) redrawPosted = view.post(redraw)
    }

    val view: SurfaceView = SurfaceView(context).apply {
        setZOrderOnTop(true)
        holder.setFormat(PixelFormat.TRANSLUCENT)
        holder.addCallback(this@TileSurface)
        // Only a picture of the tile, which the grid still announces.
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        addOnAttachStateChangeListener(
            object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) = v.viewTreeObserver.addOnDrawListener(beforeLauncherDraws)

                override fun onViewDetachedFromWindow(v: View) {
                    v.viewTreeObserver.removeOnDrawListener(beforeLauncherDraws)
                    v.removeCallbacks(redraw)
                }
            },
        )
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        hasSurface = true
        draw(holder)
        onCreated(view.surfaceControl)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) = draw(holder)

    override fun surfaceRedrawNeeded(holder: SurfaceHolder) = draw(holder)

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        hasSurface = false
    }

    private fun draw(holder: SurfaceHolder) {
        val canvas = runCatching { holder.lockHardwareCanvas() }.getOrNull() ?: return
        try {
            canvas.drawColor(Color.TRANSPARENT, PorterDuff.Mode.CLEAR)
            CanvasDrawScope().draw(density, LayoutDirection.Ltr, ComposeCanvas(canvas), Size(width.toFloat(), height.toFloat())) {
                drawLayer(picture)
            }
        } finally {
            holder.unlockCanvasAndPost(canvas)
        }
    }
}
