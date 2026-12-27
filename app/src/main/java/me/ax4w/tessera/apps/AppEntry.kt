// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.content.ComponentName
import android.os.UserHandle
import kotlinx.serialization.Serializable

/** What a tile can open and the user can pick an icon for: an app ([AppKey]) or a pinned shortcut ([ShortcutKey]). */
sealed interface LaunchKey {

    /** The package of the app, or of the app that published the shortcut. */
    val packageName: String

    /** Serial number of the user profile, from `UserManager.getSerialNumberForUser`. */
    val userSerial: Long
}

/**
 * Stable identity of a launchable app activity, safe to persist.
 *
 * An app can have several launcher activities and can be installed in several user profiles
 * (e.g. personal and work), so the key combines the component with the profile's serial number.
 *
 * @property packageName the app's package, e.g. `com.android.chrome`.
 * @property className the fully qualified launcher activity class.
 * @property userSerial serial number of the user profile, from `UserManager.getSerialNumberForUser`.
 */
@Serializable
data class AppKey(
    override val packageName: String,
    val className: String,
    override val userSerial: Long,
) : LaunchKey {
    /** The activity this key points to. */
    val component: ComponentName get() = ComponentName(packageName, className)
}

/**
 * Stable identity of a pinned app shortcut ("Add to home screen" from Chrome, a chat contact, ...),
 * safe to persist. A shortcut belongs to a package and a profile and is found again by its id.
 *
 * @property packageName the package that published the shortcut.
 * @property shortcutId the shortcut's id, unique within its package and profile.
 * @property userSerial serial number of the user profile, from `UserManager.getSerialNumberForUser`.
 */
@Serializable
data class ShortcutKey(
    override val packageName: String,
    val shortcutId: String,
    override val userSerial: Long,
) : LaunchKey

/**
 * A launchable app as shown in the app list.
 *
 * @property key persistent identity of the app.
 * @property label user-visible name: the name the user gave the app ([AppNames]), else [originalLabel].
 * @property user the profile the app belongs to; needed to launch it.
 * @property isSecondaryProfile true when the app lives in another profile than the main one,
 *   such as a work profile or private space.
 * @property originalLabel the app's own name, already resolved for the current locale.
 */
data class AppEntry(
    val key: AppKey,
    val label: String,
    val user: UserHandle,
    val isSecondaryProfile: Boolean,
    val originalLabel: String = label,
) {
    /** Whether the user gave the app a name of their own. */
    val isRenamed: Boolean get() = label != originalLabel
}
