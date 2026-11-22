// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.onboarding

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent

/** Whether Tessera is the device's home app. */
fun Context.isHomeRoleHeld(): Boolean =
    getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

/** The system dialog that asks the user whether Tessera may become the home app. */
fun Context.homeRoleRequestIntent(): Intent =
    getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)
