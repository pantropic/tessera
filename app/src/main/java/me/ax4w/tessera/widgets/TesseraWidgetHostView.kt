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
import android.view.ViewConfiguration
import kotlin.math.abs

/**
 * What a [TesseraWidgetHostView] reports to the start screen.
 */
interface WidgetTouchListener {

    /** The finger stayed down on the widget: enter edit mode with its tile selected. */
    fun onLongPress()

    /** The finger dragged vertically over the widget by [dy] pixels since the last call. */
    fun onScrollBy(dy: Float)

    /** The vertical drag ended with a velocity of [velocityY] pixels per second. */
    fun onFling(velocityY: Float)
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
 *   the widget, which gets a cancel, and calls [WidgetTouchListener.onLongPress];
 * - a mostly vertical drag steals the gesture and is forwarded as scrolling, so the start screen
 *   still scrolls when a finger lands on a widget (a full-width, fully clickable widget would
 *   otherwise block it);
 * - a mostly horizontal drag is left to the widget (a carousel, a slider).
 *
 * Taps, and drags the widget wants, work as usual. In edit mode a Compose overlay covers the view
 * so none of this runs.
 */
class TesseraWidgetHostView(context: Context) : AppWidgetHostView(context) {

    /** Receives long presses and scrolling; null detaches the view from the screen. */
    var touchListener: WidgetTouchListener? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val maxFling = ViewConfiguration.get(context).scaledMaximumFlingVelocity.toFloat()

    private var phase = Phase.Idle
    private var downX = 0f
    private var downY = 0f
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

        /** Held long enough; the gesture is ours until the finger lifts. */
        LongPressed,

        /** Dragging vertically; forwarded as scrolling. */
        Scrolling,

        /** Dragging in a direction we leave to the widget. */
        Passthrough,
    }

    private val longPress = Runnable {
        if (phase == Phase.Pending) {
            phase = Phase.LongPressed
            performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            touchListener?.onLongPress()
        }
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        track(ev)
        return phase == Phase.Scrolling || phase == Phase.LongPressed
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
                lastY = ev.rawY
                velocity = VelocityTracker.obtain().also { it.addMovement(ev) }
                postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
            }
            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(ev)
                when (phase) {
                    Phase.Pending -> {
                        val dx = ev.rawX - downX
                        val dy = ev.rawY - downY
                        if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                            removeCallbacks(longPress)
                            phase = if (abs(dy) >= abs(dx)) Phase.Scrolling else Phase.Passthrough
                            lastY = ev.rawY
                        }
                    }
                    Phase.Scrolling -> {
                        touchListener?.onScrollBy(ev.rawY - lastY)
                        lastY = ev.rawY
                    }
                    else -> Unit
                }
            }
            MotionEvent.ACTION_UP -> {
                if (phase == Phase.Scrolling) {
                    velocity?.let {
                        it.addMovement(ev)
                        it.computeCurrentVelocity(VELOCITY_UNITS, maxFling)
                        touchListener?.onFling(it.yVelocity)
                    }
                }
                reset()
            }
            MotionEvent.ACTION_CANCEL -> reset()
        }
    }

    /** Forgets the current gesture. */
    private fun reset() {
        removeCallbacks(longPress)
        velocity?.recycle()
        velocity = null
        phase = Phase.Idle
    }

    private companion object {
        /** [VelocityTracker.computeCurrentVelocity] units: pixels per second. */
        const val VELOCITY_UNITS = 1000
    }
}
