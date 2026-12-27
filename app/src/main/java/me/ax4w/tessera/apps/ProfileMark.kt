// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

/** What kind of profile an app is installed in, as far as the system tells. */
enum class ProfileKind {
    /** The profile Tessera runs in, with the user's personal apps. */
    Own,

    /** A work profile. */
    Work,

    /** The profile that holds cloned apps, second copies for another account. */
    Clone,

    /** Another kind of profile, such as the private space. */
    Other,

    /** Some second profile, on an Android version that doesn't tell launchers its kind. */
    Untold,
}

/** The mark on the icons of another profile's apps, which tells them from the user's personal copies. */
enum class ProfileMark {
    /** A work profile's app: a briefcase. */
    Work,

    /** A cloned app: two sheets. */
    Clone,
    ;

    companion object {
        /**
         * The mark for the apps of a profile of [kind], or null for none. A second profile whose kind isn't
         * told is taken for a work profile, as that is what it nearly always is.
         */
        fun of(kind: ProfileKind): ProfileMark? = when (kind) {
            ProfileKind.Work, ProfileKind.Untold -> Work
            ProfileKind.Clone -> Clone
            ProfileKind.Own, ProfileKind.Other -> null
        }
    }
}
