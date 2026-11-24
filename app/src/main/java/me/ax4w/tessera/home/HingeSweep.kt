// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.home

/*
 * The blur that follows a foldable's hinge, as pure math. Folded, the cover screen is a window onto
 * the inner screen's start grid. While the phone opens, the cover screen blurs from its outer edge
 * inwards until it is fully blurred where the inner screen takes over; on the inner screen the extra
 * grid then starts blurred, strongest at its outer edge and fading towards the crease, and comes into
 * focus as the phone opens flat. The outer edge of the cover becomes the outer edge of the extra grid,
 * so the blur seems to travel with the phone.
 *
 * A blur is described by its front: points closer to the strong edge than the front are blurred,
 * ramping up over [BLUR_SOFTNESS] behind it. Positions are fractions of the blurred area's width,
 * 0 at the strong edge.
 */

/** Hinge angle (0 closed, 180 flat) at which the inner screen takes over from the cover screen. */
const val COVER_END_DEGREES = 30f

/** Hinge angle from which the extra grid is sharp; foldables are rarely opened exactly flat. */
const val INNER_END_DEGREES = 165f

/** Over how much of the width the blur fades from full to none, as a fraction of the width. */
const val BLUR_SOFTNESS = 0.5f

/**
 * The cover screen's blur front for a hinge opened [degrees]: from the outer edge (0, closed) across
 * the screen until everything is fully blurred at [COVER_END_DEGREES]. Null while closed (no blur).
 */
fun coverBlurFront(degrees: Float): Float? {
    val progress = (degrees / COVER_END_DEGREES).coerceIn(0f, 1f)
    return if (progress <= 0f) null else progress * (1f + BLUR_SOFTNESS)
}

/**
 * The extra grid's blur front for a hinge opened [degrees]: at the crease (1, just taken over from the
 * cover), so the blur fades out towards it, back to the outer edge (0) at [INNER_END_DEGREES]. Null
 * once the grid is sharp.
 */
fun innerBlurFront(degrees: Float): Float? {
    val progress = ((degrees - COVER_END_DEGREES) / (INNER_END_DEGREES - COVER_END_DEGREES)).coerceIn(0f, 1f)
    return if (progress >= 1f) null else 1f - progress
}

/**
 * Whether the status bar is hidden with the hinge opened [degrees]: while the phone is part-way
 * open, from the first degree of the cover's blur until the extra grid is sharp. The system draws
 * the status bar above the app, so it can't be blurred along; hidden, its icons don't sit sharp on
 * top of the blur.
 */
fun hidesStatusBar(degrees: Float): Boolean = degrees > 0f && degrees < INNER_END_DEGREES

/**
 * How blurred (0 sharp, 1 full) the point at [position] is behind [front]; positions as fractions of
 * the width from the strong edge. The blur shader computes the same per pixel (`HingeBlur.kt`).
 */
fun blurAmount(position: Float, front: Float): Float = ((front - position) / BLUR_SOFTNESS).coerceIn(0f, 1f)
