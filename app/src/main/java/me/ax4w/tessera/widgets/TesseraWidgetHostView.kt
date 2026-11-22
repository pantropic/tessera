// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.widgets

import android.appwidget.AppWidgetHostView
import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.util.SizeF
import android.view.HapticFeedbackConstants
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
     * The finger stayed down on the widget: enter edit mode with its tile picked up, held at
     * ([grabX], [grabY]) inside the view. The same finger now drags the tile through [onDrag].
     */
    fun onLongPress(grabX: Float, grabY: Float)

    /** The finger that picked the tile up moved by ([dx], [dy]) since the last call. */
    fun onDrag(dx: Float, dy: Float)

    /** The finger that picked the tile up lifted, or the gesture was cancelled. */
    fun onDragEnd()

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
 * - a long press (no movement past touch slop for the long-press timeout) steals the gesture from
 *   the widget, which gets a cancel, and calls [WidgetTouchListener.onLongPress]; the same finger
 *   then keeps dragging the tile ([WidgetTouchListener.onDrag]) until it lifts;
 * - a mostly vertical drag steals the gesture and is forwarded as scrolling, so the start screen
 *   still scrolls when a finger lands on a widget (a full-width, fully clickable widget would
 *   otherwise block it);
 * - a mostly horizontal drag (at least twice as far across as up or down, and further than twice the
 *   touch slop) is forwarded to the home pager, so Start and the app list can be swiped between even
 *   when the swipe begins on a widget, unless a view under the finger can itself scroll that way
 *   (a horizontally scrolling list), in which case the widget keeps it.
 *
 * Taps, and drags the widget wants, work as usual. In edit mode a Compose overlay covers the view
 * so none of this runs.
 */
class TesseraWidgetHostView(context: Context) : AppWidgetHostView(context) {

    /** Receives long presses, drags and scrolling; null detaches the view from the screen. */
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

        /** Finger down, undecided between tap, long press and drag. */
        Pending,

        /** Held long enough; the gesture is ours until the finger lifts and moves the picked-up tile. */
        LongPressed,

        /** Dragging vertically; forwarded as scrolling. */
        Scrolling,

        /** Dragging sideways, but not yet far enough to tell a page swipe from the widget's own gesture. */
        HorizontalUndecided,

        /** Dragging horizontally; forwarded to the home pager. */
        PageSwiping,

        /** Dragging in a direction we leave to the widget. */
        Passthrough,
    }

    private val longPress = Runnable {
        if (phase == Phase.Pending) {
            phase = Phase.LongPressed
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            touchListener?.let {
                it.onLongPress(downLocalX, downLocalY)
                // The finger may have drifted (within touch slop) since it went down.
                it.onDrag(latestX - downX, latestY - downY)
            }
            lastX = latestX
            lastY = latestY
        }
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
        updateAppWidgetSize(Bundle(), listOf(size))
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
                postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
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
        val dx = latestX - downX
        val dy = latestY - downY
        when (phase) {
            Phase.Pending -> if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                removeCallbacks(longPress)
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
            Phase.LongPressed -> {
                touchListener?.onDrag(latestX - lastX, latestY - lastY)
                lastX = latestX
                lastY = latestY
            }
            else -> Unit
        }
    }

    /** Forgets the current gesture; a picked-up tile is put down. */
    private fun reset() {
        removeCallbacks(longPress)
        if (phase == Phase.LongPressed) touchListener?.onDragEnd()
        velocity?.recycle()
        velocity = null
        phase = Phase.Idle
    }

    /** Whether the gesture in this [Phase] belongs to this view rather than to the widget's views. */
    private val Phase.stealsGesture: Boolean
        get() = this == Phase.Scrolling || this == Phase.LongPressed || this == Phase.PageSwiping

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
