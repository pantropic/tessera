// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

/*
 * Timing of the face cycle: pure functions, so the start screen only has to run the clock.
 *
 * A tile with live faces shows slot 0 (its normal icon and label) and then slots 1..n (its live
 * faces), one after the other. Each tile derives its timing from its id, so a tile always keeps
 * the same rhythm and neighbors do not flip in sync.
 */

/** Shortest time a face stays up, in milliseconds. */
private const val DWELL_MIN_MS = 6_000L

/** Distinct dwell times between the shortest and the longest (10 s) face duration, 100 ms apart. */
private const val DWELL_STEPS = 41

/** Distinct start delays, 100 ms apart (the longest is just under 10 s). */
private const val START_STEPS = 97

/** Granularity of the per-tile timing, in milliseconds. */
private const val STEP_MS = 100L

/** How long the tile with [tileId] shows each face: 6 to 10 seconds, the same on every call. */
fun faceDwellMillis(tileId: String): Long = DWELL_MIN_MS + Math.floorMod(tileId.hashCode(), DWELL_STEPS) * STEP_MS

/**
 * How long the tile with [tileId] waits before its first change of face, 0 to about 10 seconds,
 * the same on every call. Staggers tiles that appear together.
 */
fun faceStartDelayMillis(tileId: String): Long =
    Math.floorMod(tileId.hashCode() * 7 + 13, START_STEPS) * STEP_MS

/** The slot after [current] on a tile with [faceCount] live faces: the front slot 0, then 1..[faceCount], around. */
fun nextFaceSlot(current: Int, faceCount: Int): Int = (current + 1) % (faceCount + 1)

/**
 * The one slot to show when nothing cycles (reduced motion): the first live face, which for every
 * source is the most informative one, or the front face if there is none.
 */
fun staticFaceSlot(faceCount: Int): Int = if (faceCount > 0) 1 else 0
