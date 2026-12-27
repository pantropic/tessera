// SPDX-License-Identifier: Apache-2.0
@file:Suppress("ktlint:standard:filename") // Named after its job, asking the system about profiles.

package me.ax4w.tessera.apps

import android.content.pm.LauncherApps
import android.os.Build
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

/** The mark for the apps of [user]'s profile (see [ProfileMark.of]). */
internal fun LauncherApps.profileMark(user: UserHandle): ProfileMark? = ProfileMark.of(profileKind(user))

/** The kind of [user]'s profile. Android tells launchers since version 15. */
private fun LauncherApps.profileKind(user: UserHandle): ProfileKind = when {
    user == Process.myUserHandle() -> ProfileKind.Own
    Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM -> ProfileKind.Untold
    else -> when (getLauncherUserInfo(user)?.userType) {
        UserManager.USER_TYPE_PROFILE_MANAGED -> ProfileKind.Work
        UserManager.USER_TYPE_PROFILE_CLONE -> ProfileKind.Clone
        else -> ProfileKind.Other
    }
}
