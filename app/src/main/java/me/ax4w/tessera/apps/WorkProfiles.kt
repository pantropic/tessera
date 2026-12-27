// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.annotation.SuppressLint
import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

/**
 * Whether a profile is a work profile, whose apps get a briefcase on their icon.
 *
 * Android tells launchers what kind of profile it is since version 15, which also brought the private space.
 * Before that a second profile is taken for a work profile, as that is what it nearly always is.
 *
 * @param isOwnProfile whether it is the profile Tessera runs in, whose apps are never marked.
 * @param tellsType whether this Android version tells the type of a profile.
 * @param type the profile's type, one of `UserManager.USER_TYPE_PROFILE_*`; null if the system didn't say.
 */
@SuppressLint("InlinedApi") // A constant string, so it is safe to name on versions that don't know it.
internal fun isWorkProfile(isOwnProfile: Boolean, tellsType: Boolean, type: String?): Boolean = when {
    isOwnProfile -> false
    tellsType -> type == UserManager.USER_TYPE_PROFILE_MANAGED
    else -> true
}

/** Whether [user] is a work profile, asked from the system (see [isWorkProfile]). */
internal fun LauncherApps.isWorkProfile(user: UserHandle): Boolean {
    val tellsType = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM
    return isWorkProfile(
        isOwnProfile = user == Process.myUserHandle(),
        tellsType = tellsType,
        type = if (tellsType) getLauncherUserInfo(user)?.userType else null,
    )
}
