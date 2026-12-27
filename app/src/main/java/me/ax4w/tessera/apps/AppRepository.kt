// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.apps

import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import java.text.Collator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import me.ax4w.tessera.iconpacks.IconPackRepository

/**
 * Source of truth for installed, launchable apps.
 *
 * Wraps [LauncherApps], the platform API meant for home-screen apps. It covers every user
 * profile, respects package visibility, and reports installs, removals and updates through a
 * callback, which keeps [apps] current without polling.
 *
 * @param context application context.
 * @param scope long-lived scope that keeps [apps] collected.
 * @param appNames the names the user gave apps ([AppNames]); applied to [apps], so every screen shows them.
 */
class AppRepository(
    private val context: Context,
    scope: CoroutineScope,
    appNames: Flow<Map<AppKey, String>>,
) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    /** Installed icon packs and their icons; read through [icons], listed by the icon pack picker. */
    val iconPacks = IconPackRepository(context)

    /** Reads and launches the shortcuts apps publish (the long-press actions) and the ones pinned as tiles. */
    val shortcuts = AppShortcuts(context, launcherApps, userManager)

    /** Loads and caches app and shortcut icons; evicted automatically when a package changes. */
    val icons = AppIconLoader(context, launcherApps, userManager, iconPacks, shortcuts)

    private val _profileMarks = MutableStateFlow<Map<Long, ProfileMark>>(emptyMap())

    /** The marks for the apps and shortcuts of work and clone profiles, by the profile's serial number. Kept current with [apps]. */
    val profileMarks: StateFlow<Map<Long, ProfileMark>> = _profileMarks

    private val _shortcutRevision = MutableStateFlow(0)

    /**
     * Counts the changes that may affect pinned shortcuts (package changes and shortcut updates), so
     * a collector can look them up again. Only runs while [apps] is collected, which is always.
     */
    val shortcutRevision: StateFlow<Int> = _shortcutRevision

    /**
     * All launchable apps across profiles, under the names the user gave them and sorted by those.
     * Tessera itself is excluded.
     */
    val apps: StateFlow<List<AppEntry>> = combine(
        packageChanges().map { loadApps() }.flowOn(Dispatchers.IO),
        appNames,
    ) { apps, names ->
        if (names.isEmpty()) {
            apps
        } else {
            apps.map { it.copy(label = AppNames.labelOf(it.key, it.originalLabel, names)) }.sortedByLabel()
        }
    }
        .flowOn(Dispatchers.Default)
        .stateIn(scope, SharingStarted.Eagerly, emptyList())

    /**
     * Launches [key]'s activity.
     *
     * @param sourceBounds on-screen bounds of the tapped element, so the app-open animation
     *   starts from it.
     * @param options activity options, e.g. a launch animation.
     * @return false if the app could not be started (uninstalled, disabled, profile paused).
     */
    fun launch(key: AppKey, sourceBounds: Rect? = null, options: Bundle? = null): Boolean =
        withUser(key) { user ->
            launcherApps.startMainActivity(key.component, user, sourceBounds, options)
        }

    /** Opens the system "App info" page for [key]. Returns false on failure. */
    fun openAppInfo(key: AppKey, sourceBounds: Rect? = null): Boolean =
        withUser(key) { user ->
            launcherApps.startAppDetailsActivity(key.component, user, sourceBounds, null)
        }

    /**
     * Builds the system uninstall dialog intent for [key]'s package. The caller starts it from
     * an Activity. Returns null if the profile no longer exists.
     */
    fun uninstallIntent(key: AppKey): Intent? {
        val user = userFor(key) ?: return null
        return Intent(Intent.ACTION_DELETE, Uri.fromParts("package", key.packageName, null))
            .putExtra(Intent.EXTRA_USER, user)
    }

    /** Resolves the [UserHandle] stored in [key], or null if that profile was removed. */
    fun userFor(key: AppKey): UserHandle? = userManager.getUserForSerialNumber(key.userSerial)

    /** Builds an [AppKey] for an activity in [user]'s profile. */
    fun keyFor(info: LauncherActivityInfo): AppKey = AppKey(
        packageName = info.componentName.packageName,
        className = info.componentName.className,
        userSerial = userManager.getSerialNumberForUser(info.user),
    )

    /** Runs [action] with the user for [key], turning platform failures into `false`. */
    private inline fun withUser(key: AppKey, action: (UserHandle) -> Unit): Boolean {
        val user = userFor(key) ?: return false
        return runCatching { action(user) }
            .onFailure { Log.w(TAG, "Could not start ${key.component}", it) }
            .isSuccess
    }

    /**
     * Queries every profile for launcher activities, sorted by their own names, and brings [profileMarks] up to
     * date with the profiles there are. Runs on an IO thread.
     */
    private fun loadApps(): List<AppEntry> {
        val mainUser = Process.myUserHandle()
        val profiles = userManager.userProfiles
        _profileMarks.value = buildMap {
            profiles.forEach { user -> launcherApps.profileMark(user)?.let { put(userManager.getSerialNumberForUser(user), it) } }
        }
        return profiles
            .flatMap { user -> launcherApps.getActivityList(null, user) }
            .filterNot { it.componentName.packageName == context.packageName }
            .map { info ->
                AppEntry(
                    key = keyFor(info),
                    label = info.label.toString().trim(),
                    user = info.user,
                    isSecondaryProfile = info.user != mainUser,
                )
            }
            .sortedByLabel()
    }

    /** These apps in the locale's alphabetical order of their shown names. */
    private fun List<AppEntry>.sortedByLabel(): List<AppEntry> {
        val collator = Collator.getInstance()
        return sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    /**
     * Emits once immediately and again after any package change. Icon cache entries for the
     * changed packages are evicted before the emission so reloads see fresh icons.
     */
    private fun packageChanges(): Flow<Unit> = callbackFlow {
        fun changed(vararg packages: String) {
            packages.forEach(icons::evict)
            _shortcutRevision.update { it + 1 }
            trySend(Unit)
        }

        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackagesAvailable(packages: Array<String>, user: UserHandle, replacing: Boolean) =
                changed(*packages)
            override fun onPackagesUnavailable(packages: Array<String>, user: UserHandle, replacing: Boolean) =
                changed(*packages)
            override fun onPackagesSuspended(packages: Array<String>, user: UserHandle) = changed(*packages)
            override fun onPackagesUnsuspended(packages: Array<String>, user: UserHandle) = changed(*packages)

            // Shortcut changes do not change the app list, so only the pinned shortcuts hear of them.
            override fun onShortcutsChanged(packageName: String, shortcuts: List<ShortcutInfo>, user: UserHandle) {
                icons.evict(packageName)
                _shortcutRevision.update { it + 1 }
            }
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        send(Unit)
        awaitClose { launcherApps.unregisterCallback(callback) }
    }.conflate()

    private companion object {
        const val TAG = "AppRepository"
    }
}
