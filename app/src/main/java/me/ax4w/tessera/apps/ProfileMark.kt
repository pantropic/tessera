// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.annotation.SuppressLint
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

/** The mark on the icons of another profile's apps, which tells them from the user's personal copies. */
enum class ProfileMark {
    /** A work profile's app: a briefcase. */
    Work,

    /** A cloned app, a second copy for another account: two sheets. */
    Clone,
    ;

    companion object {
        /**
         * The mark for the apps of a profile, or null for none (also for kinds of profiles Tessera doesn't know).
         *
         * Android tells launchers what kind of profile it is since version 15. Before that a second profile is
         * taken for a work profile, as that is what it nearly always is.
         *
         * @param isOwnProfile whether it is the profile Tessera runs in, whose apps are never marked.
         * @param tellsType whether this Android version tells the type of a profile.
         * @param type the profile's type, one of `UserManager.USER_TYPE_PROFILE_*`; null if the system didn't say.
         */
        @SuppressLint("InlinedApi") // Constant strings, so they are safe to name on versions that don't know them.
        fun of(isOwnProfile: Boolean, tellsType: Boolean, type: String?): ProfileMark? = when {
            isOwnProfile -> null
            !tellsType -> Work
            type == UserManager.USER_TYPE_PROFILE_MANAGED -> Work
            type == UserManager.USER_TYPE_PROFILE_CLONE -> Clone
            else -> null
        }
    }
}

/** The mark for the apps of [user]'s profile, asked from the system (see [ProfileMark.of]). */
internal fun LauncherApps.profileMark(user: UserHandle): ProfileMark? {
    val tellsType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
    return ProfileMark.of(
        isOwnProfile = user == Process.myUserHandle(),
        tellsType = tellsType,
        type = if (tellsType) getLauncherUserInfo(user)?.userType else null,
    )
}
