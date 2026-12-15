// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.widgets

import android.annotation.SuppressLint
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetProviderInfo
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import androidx.core.view.isVisible
import kotlin.math.abs
import kotlin.math.sign

/**
 * What a [TesseraWidgetHostView] reports to the start screen. All distances are in pixels of the
 * screen (x grows to the right).
 */
interface WidgetTouchListener {

    /** Whether horizontal swipes may be relayed to the home pager; if false they are left to the widget. */
    val relaysPageSwipes: Boolean

    /**
     * Whether the tile is being dragged right now (a long press picked it up). The view then
     * leaves the gesture alone: scrolling or swiping the pager must not start under the dragged tile.
     */
    val isTileDragging: Boolean

    /** The finger dragged vertically over the widget by [dy] pixels since the last call. */
    fun onScrollBy(dy: Float)

    /** The vertical drag ended with a velocity of [velocityY] pixels per second. */
    fun onFling(velocityY: Float)

    /** The finger dragged horizontally over the widget by [dx] pixels since the last call: move the home pager. */
    fun onPageSwipeBy(dx: Float)

    /** The horizontal drag ended with a velocity of [velocityX] pixels per second. */
    fun onPageSwipeFling(velocityX: Float)
}

/**
 * An [AppWidgetHostView] that lets the start screen keep its own gestures.
 *
 * A widget's views swallow touches, so the grid's long-press and scroll detectors (which live in
 * Compose, around this view) would never see a touch that starts on a widget. This view watches
 * the touches itself, in [onInterceptTouchEvent] while its children handle them and in
 * [onTouchEvent] otherwise (it accepts every touch, so it sees even those no child wants):
 *
 * - a mostly vertical drag steals the gesture and is forwarded as scrolling, so the start screen
 *   still scrolls when a finger lands on a widget (a full-width, fully clickable widget would
 *   otherwise block it);
 * - a mostly horizontal drag (at least twice as far across as up or down, and further than twice the
 *   touch slop) is forwarded to the home pager, so Start and the app list can be swiped between even
 *   when the swipe begins on a widget, unless a view under the finger can itself scroll that way
 *   (a horizontally scrolling list), in which case the widget keeps it.
 *
 * Long press and the drag that follows it are deliberately not handled here: a View only sees the
 * touches Compose forwards to it, and Compose stops forwarding (or re-targets them) as soon as the
 * grid enters edit mode in the middle of the gesture, so the same finger could not carry on into a
 * drag. They are detected in Compose instead, in the initial pointer pass above the view
 * (`widgetLongPressDrag` in the start package), which sees every event of the finger; the view only checks
 * [WidgetTouchListener.isTileDragging] to stay out of the way.
 *
 * Taps, and drags the widget wants, work as usual. In edit mode a Compose overlay covers the view
 * so none of this runs.
 *
 * The view drops the padding the platform puts around every widget (8 dp a side, see
 * [getDefaultPaddingForWidget]): the start grid already keeps tiles apart, so with it a widget sat
 * inset from the tiles around it. The widget's own background fills its slot, like a tile.
 */
class TesseraWidgetHostView(context: Context) : AppWidgetHostView(context) {

    /** Receives scrolling and page swipes; null detaches the view from the screen. */
    var touchListener: WidgetTouchListener? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val maxFling = ViewConfiguration.get(context).scaledMaximumFlingVelocity.toFloat()

    private var phase = Phase.Idle

    /** Where the finger went down, in screen pixels and (for [downLocalX]) inside this view. */
    private var downX = 0f
    private var downY = 0f
    private var downLocalX = 0f
    private var downLocalY = 0f

    /** The finger's latest position, and the position the listener was last told about. */
    private var latestX = 0f
    private var latestY = 0f
    private var lastX = 0f
    private var lastY = 0f
    private var velocity: VelocityTracker? = null

    /** The size last handed to the widget, so an unchanged size is not sent again. */
    private var lastSize: SizeF? = null

    /** Where a gesture on this view stands. */
    private enum class Phase {
        /** No finger down. */
        Idle,

        /** Finger down, undecided between tap and drag. */
        Pending,

        /** Dragging vertically; forwarded as scrolling. */
        Scrolling,

        /** Dragging sideways, but not yet far enough to tell a page swipe from the widget's own gesture. */
        HorizontalUndecided,

        /** Dragging horizontally; forwarded to the home pager. */
        PageSwiping,

        /** Dragging in a direction we leave to the widget. */
        Passthrough,
    }

    override fun setAppWidget(appWidgetId: Int, info: AppWidgetProviderInfo?) {
        super.setAppWidget(appWidgetId, info)
        // The platform has just set its default padding; the grid's gaps already space widgets out.
        setPadding(0, 0, 0, 0)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        return phase.stealsGesture
    }

    // The gesture is never a click of this view: taps reach the widget's own views, so no performClick.
    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        track(event)
        return true
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        reset()
    }

    /**
     * Tells the widget it is [widthDp] by [heightDp] dp large, so it can pick a responsive layout.
     * Does nothing if that is already the size it knows.
     */
    fun setSizeDp(widthDp: Float, heightDp: Float) {
        val size = SizeF(widthDp, heightDp)
        if (size == lastSize) return
        lastSize = size
        // The platform takes its default padding off the size, which this view doesn't have.
        val padding = getDefaultPaddingForWidget(context, appWidgetInfo?.provider, null)
        val density = resources.displayMetrics.density
        val (width, height) = platformWidgetSizeDp(
            widthDp,
            heightDp,
            paddingWidthDp = (padding.left + padding.right) / density,
            paddingHeightDp = (padding.top + padding.bottom) / density,
        )
        updateAppWidgetSize(Bundle(), listOf(SizeF(width, height)))
    }

    /** Advances the gesture state machine with [ev]. */
    private fun track(ev: MotionEvent) {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                reset()
                phase = Phase.Pending
                downX = ev.rawX
                downY = ev.rawY
                downLocalX = ev.x
                downLocalY = ev.y
                latestX = downX
                latestY = downY
                lastX = downX
                lastY = downY
                velocity = VelocityTracker.obtain().also { it.addMovement(ev) }
            }
            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(ev)
                latestX = ev.rawX
                latestY = ev.rawY
                onMove()
            }
            MotionEvent.ACTION_UP -> {
                velocity?.let { tracker ->
                    tracker.addMovement(ev)
                    tracker.computeCurrentVelocity(VELOCITY_UNITS, maxFling)
                    when (phase) {
                        Phase.Scrolling -> touchListener?.onFling(tracker.yVelocity)
                        Phase.PageSwiping -> touchListener?.onPageSwipeFling(tracker.xVelocity)
                        else -> Unit
                    }
                }
                reset()
            }
            MotionEvent.ACTION_CANCEL -> reset()
        }
    }

    /** Decides what a finger that moved to ([latestX], [latestY]) is doing, and forwards the movement. */
    private fun onMove() {
        if (touchListener?.isTileDragging == true) {
            // A long press picked the tile up (Compose saw it): the finger belongs to the drag.
            phase = Phase.Passthrough
            return
        }
        val dx = latestX - downX
        val dy = latestY - downY
        when (phase) {
            Phase.Pending -> if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                phase = when {
                    abs(dy) >= abs(dx) -> Phase.Scrolling
                    touchListener?.relaysPageSwipes == true -> Phase.HorizontalUndecided
                    else -> Phase.Passthrough
                }
                lastX = latestX
                lastY = latestY
            }
            Phase.HorizontalUndecided -> if (abs(dx) > 2 * touchSlop) {
                phase = if (abs(dx) >= 2 * abs(dy) && !hasHorizontalScrollAt(downLocalX, downLocalY, sign(-dx).toInt())) {
                    Phase.PageSwiping
                } else {
                    Phase.Passthrough
                }
                lastX = latestX
                lastY = latestY
            }
            Phase.Scrolling -> {
                touchListener?.onScrollBy(latestY - lastY)
                lastY = latestY
            }
            Phase.PageSwiping -> {
                touchListener?.onPageSwipeBy(latestX - lastX)
                lastX = latestX
            }
            else -> Unit
        }
    }

    /** Forgets the current gesture. */
    private fun reset() {
        velocity?.recycle()
        velocity = null
        phase = Phase.Idle
    }

    /** Whether the gesture in this [Phase] belongs to this view rather than to the widget's views. */
    private val Phase.stealsGesture: Boolean
        get() = this == Phase.Scrolling || this == Phase.PageSwiping

    private companion object {
        /** [VelocityTracker.computeCurrentVelocity] units: pixels per second. */
        const val VELOCITY_UNITS = 1000
    }
}

/**
 * Whether this view, or a view under the point ([x], [y]) in its own coordinates, can scroll
 * horizontally in [direction] (negative: towards the start of its content, positive: towards the end).
 */
private fun View.hasHorizontalScrollAt(x: Float, y: Float, direction: Int): Boolean {
    if (canScrollHorizontally(direction)) return true
    if (this !is ViewGroup) return false
    for (index in childCount - 1 downTo 0) {
        val child = getChildAt(index)
        val childX = x + scrollX - child.left
        val childY = y + scrollY - child.top
        if (child.isVisible && childX >= 0 && childY >= 0 && childX < child.width && childY < child.height) {
            return child.hasHorizontalScrollAt(childX, childY, direction)
        }
    }
    return false
}
