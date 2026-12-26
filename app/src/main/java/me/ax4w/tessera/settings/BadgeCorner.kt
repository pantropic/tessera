// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * Notification badge position, stored by name. Start and end follow the reading direction.
 *
 * @property end whether the badge sits on the trailing side.
 * @property bottom whether the badge sits below the tile center.
 */
enum class BadgeCorner(val end: Boolean, val bottom: Boolean) {
    TopStart(false, false),
    TopEnd(true, false),
    BottomStart(false, true),
    BottomEnd(true, true),
    ;

    /** The physical side for the current reading direction. */
    fun isRight(rtl: Boolean): Boolean = end != rtl

    companion object {
        /** Older backups and unknown choices keep the original position. */
        fun fromName(name: String?, default: BadgeCorner = TopEnd): BadgeCorner =
            entries.firstOrNull { it.name == name } ?: default
    }
}
