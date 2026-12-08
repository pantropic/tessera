// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.weather

import kotlin.math.roundToLong
import kotlinx.serialization.Serializable

/**
 * A point on Earth in decimal degrees.
 *
 * @property latitude degrees north (negative: south).
 * @property longitude degrees east (negative: west).
 */
@Serializable
data class Coordinates(val latitude: Double, val longitude: Double) {

    /**
     * These coordinates rounded to two decimals (about a kilometer). Everything sent to the weather
     * service goes through this, so the exact position never leaves the device.
     */
    fun rounded(): Coordinates = Coordinates(latitude.roundTo2(), longitude.roundTo2())
}

/** This value rounded to two decimal places. */
private fun Double.roundTo2(): Double = (this * 100).roundToLong() / 100.0

/**
 * The freshest of [fixes] that is at most [maxAgeMillis] old ([ageMillis]), or null if none is. Lets the
 * location lookup prefer a position the system already has over switching on a radio.
 */
fun <T> freshestWithin(fixes: List<T>, ageMillis: (T) -> Long, maxAgeMillis: Long): T? =
    fixes.filter { ageMillis(it) in 0..maxAgeMillis }.minByOrNull(ageMillis)
