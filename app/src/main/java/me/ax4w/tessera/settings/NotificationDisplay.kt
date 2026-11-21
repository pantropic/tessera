// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

/**
 * What app tiles show of their app's notifications.
 *
 * Stored by [name]; the names are persisted, so never rename them.
 */
enum class NotificationDisplay {
    /** A count badge, and the newest notifications as faces that take turns with the icon. */
    Previews,

    /** A count badge only. */
    CountOnly,

    /** Nothing. */
    Off,
    ;

    companion object {
        /** The display stored as [name], or [default] if [name] is null or unknown. */
        fun fromName(name: String?, default: NotificationDisplay = Previews): NotificationDisplay =
            entries.firstOrNull { it.name == name } ?: default
    }
}
