// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * What floats at the bottom of the home screen to search apps. With any of them the app list's own search
 * field is at the bottom too, so it stays where the thumb is. The names are stored.
 */
enum class HomeSearch {
    /** Nothing; the app list's search field is at the top. */
    Off,

    /** A bar across the screen. */
    Bar,

    /** A round button on the left. */
    ButtonLeft,

    /** A round button on the right. */
    ButtonRight,

    ;

    companion object {
        /** The choice stored as [name], or else [Bar] if one of the switches it replaced was on ([oldSwitch]). */
        fun fromName(name: String?, oldSwitch: Boolean): HomeSearch =
            entries.firstOrNull { it.name == name } ?: if (oldSwitch) Bar else Off
    }
}
