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

/** How recently a message must have arrived for a tile that just appeared to show it at once. */
const val FRESH_MESSAGE_MILLIS = 30_000L

/**
 * The slot of the newest message among the [cycling] faces that arrived after [shownUntil], with its time; null
 * if none did.
 */
fun newMessageSlot(cycling: List<TileFace>, shownUntil: Long): Pair<Int, Long>? =
    cycling.mapIndexedNotNull { index, face ->
        val time = when (face) {
            is NotificationFace -> face.postTime
            is NotificationListFace -> face.postTime
            else -> return@mapIndexedNotNull null
        }
        (index + 1 to time).takeIf { time > shownUntil }
    }.maxByOrNull { it.second }

/** The slot after [current] on a tile with [faceCount] live faces: the front slot 0, then 1..[faceCount], around. */
fun nextFaceSlot(current: Int, faceCount: Int): Int = (current + 1) % (faceCount + 1)
