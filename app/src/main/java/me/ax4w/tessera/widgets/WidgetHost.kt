// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.widgets

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.DeadObjectException
import android.os.TransactionTooLargeException
import android.os.UserHandle
import android.os.UserManager
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.withContext
import me.ax4w.tessera.tiles.WidgetProvider

/**
 * What the start screen needs to know about a widget that is on the grid.
 *
 * @property label the widget's name, for screen readers.
 * @property limits its size limits.
 */
data class WidgetFacts(val label: String, val limits: WidgetLimits)

/**
 * One widget a provider offers, as listed in the picker.
 *
 * @property provider identity of the provider; what a slot stores.
 * @property label the widget's name.
 * @property limits its size limits.
 * @property info the platform description; the picker reads its preview and the binding its
 *   configuration activity from it.
 */
class WidgetProviderEntry(
    val provider: WidgetProvider,
    val label: String,
    val limits: WidgetLimits,
    val info: AppWidgetProviderInfo,
)

/**
 * The widgets of one app, for one header in the picker.
 *
 * @property appLabel the app's name (badged for work profile apps).
 * @property icon the app's icon, or null if it could not be loaded.
 * @property widgets the app's widgets, by name.
 */
class WidgetAppGroup(
    val appLabel: String,
    val icon: ImageBitmap?,
    val widgets: List<WidgetProviderEntry>,
)

/**
 * Tessera's connection to the system's app widget service: one [AppWidgetHost] with a fixed id, so
 * the widgets keep their ids (and their state) across restarts.
 *
 * Widgets are ids that live in the host until [deleteId] frees them. The layout stores which id
 * fills which slot; this class never decides that, it only allocates, binds, creates views and
 * answers questions about providers. The activity forwards the configuration screen's result
 * through [onConfigureResult].
 *
 * @param context the application context.
 */
class WidgetHost(private val context: Context) {

    private val manager = AppWidgetManager.getInstance(context)
    private val userManager = context.getSystemService(UserManager::class.java)
    private val packageManager = context.packageManager

    private val host = object : AppWidgetHost(context, HOST_ID) {
        override fun onCreateView(
            context: Context,
            appWidgetId: Int,
            appWidget: AppWidgetProviderInfo?,
        ): AppWidgetHostView = TesseraWidgetHostView(context)
    }

    /** Facts about bound widgets by id; filled on demand, dropped when the id is freed. */
    private val facts = ConcurrentHashMap<Int, WidgetFacts>()

    private val _configureResults = MutableSharedFlow<Int>(extraBufferCapacity = 1)

    /** Result codes of widget configuration screens, in the order they finish. */
    val configureResults: SharedFlow<Int> = _configureResults

    /**
     * Starts delivering widget updates to the views; call while the launcher is visible. Updates too big for one
     * transaction are skipped instead of crashing.
     */
    fun startListening() {
        try {
            host.startListening()
        } catch (e: RuntimeException) {
            if (e.cause !is TransactionTooLargeException && e.cause !is DeadObjectException) throw e
            Log.w(TAG, "Could not read all widget updates", e)
        }
    }

    /** Stops delivering updates; call when the launcher is no longer visible. */
    fun stopListening() = host.stopListening()

    /** Reserves a new widget id. It must be bound, then saved in a slot or freed with [deleteId]. */
    fun allocateId(): Int = host.allocateAppWidgetId()

    /** Frees [appWidgetId] and everything the system keeps for it. */
    fun deleteId(appWidgetId: Int) {
        facts.remove(appWidgetId)
        host.deleteAppWidgetId(appWidgetId)
    }

    /** Every widget id the host currently holds, whether or not a slot references it. */
    fun hostIds(): List<Int> = host.appWidgetIds.toList()

    /**
     * Binds [appWidgetId] to [provider] if the system allows it without asking (the user already
     * agreed for this provider, or Tessera may bind on its own).
     *
     * @return whether the id is bound now.
     */
    fun bindIfAllowed(appWidgetId: Int, provider: WidgetProvider): Boolean =
        manager.bindAppWidgetIdIfAllowed(appWidgetId, userOf(provider), provider.component(), null)

    /** The system's "allow this app to create widgets" dialog for binding [appWidgetId] to [provider]. */
    fun bindPermissionIntent(appWidgetId: Int, provider: WidgetProvider): Intent =
        Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider.component())
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, userOf(provider))

    /** Whether the widget behind [appWidgetId] has a configuration screen that should run first. */
    fun needsConfiguration(appWidgetId: Int): Boolean =
        manager.getAppWidgetInfo(appWidgetId)?.configure != null

    /**
     * Whether the widget behind [appWidgetId] works without being configured (Android 12), so a
     * cancelled configuration screen does not have to discard it.
     */
    fun configurationIsOptional(appWidgetId: Int): Boolean {
        val info = manager.getAppWidgetInfo(appWidgetId) ?: return false
        return (info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL) != 0
    }

    /**
     * Opens the widget's configuration screen; the outcome arrives in [activity]'s `onActivityResult`.
     *
     * @return false if the screen can't be opened; no result follows then.
     */
    fun startConfiguration(activity: Activity, appWidgetId: Int): Boolean {
        try {
            host.startAppWidgetConfigureActivityForResult(activity, appWidgetId, 0, REQUEST_CONFIGURE, null)
            return true
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No configuration screen for widget $appWidgetId", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Configuration screen of widget $appWidgetId is off limits", e)
        }
        return false
    }

    /** Called by the activity with the result of the configuration screen. */
    fun onConfigureResult(resultCode: Int) {
        _configureResults.tryEmit(resultCode)
    }

    /** A view showing the widget [appWidgetId]; it updates itself while the host is listening. */
    fun createView(context: Context, appWidgetId: Int): TesseraWidgetHostView =
        host.createView(context, appWidgetId, manager.getAppWidgetInfo(appWidgetId)) as TesseraWidgetHostView

    /** Name and size limits of the bound widget [appWidgetId], or null if its provider is gone. */
    fun factsOf(appWidgetId: Int): WidgetFacts? = facts[appWidgetId] ?: manager.getAppWidgetInfo(appWidgetId)?.let { info ->
        WidgetFacts(info.loadLabel(packageManager), limitsOf(info)).also { facts[appWidgetId] = it }
    }

    /** The providers that are installed right now, for [cleanUpWidgets]. */
    suspend fun installedProviders(): Set<WidgetProvider> = withContext(Dispatchers.IO) {
        profiles().flatMap { user -> manager.getInstalledProvidersForProfile(user).map { it.toKey(user) } }.toSet()
    }

    /**
     * Every widget that can sit on the start screen, grouped by app: those meant for the home
     * screen, from every profile, with apps and their widgets sorted by name.
     */
    suspend fun providers(): List<WidgetAppGroup> = withContext(Dispatchers.IO) {
        profiles()
            .flatMap { user ->
                manager.getInstalledProvidersForProfile(user)
                    .filter { (it.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN) != 0 }
                    .map { info ->
                        WidgetProviderEntry(info.toKey(user), info.loadLabel(packageManager), limitsOf(info), info)
                    }
            }
            .groupBy { it.provider.packageName to it.provider.userSerial }
            .map { (_, entries) -> appGroup(entries) }
            .sortedBy { it.appLabel.lowercase() }
    }

    /** The picker group for widgets of one app (all [entries] share a package and profile). */
    private fun appGroup(entries: List<WidgetProviderEntry>): WidgetAppGroup {
        val first = entries.first()
        val user = userOf(first.provider)
        val packageName = first.provider.packageName
        val label = runCatching {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getUserBadgedLabel(packageManager.getApplicationLabel(appInfo), user).toString()
        }.getOrDefault(packageName)
        val icon = runCatching {
            packageManager.getUserBadgedIcon(packageManager.getApplicationIcon(packageName), user)
                .toBitmap(ICON_PX, ICON_PX).asImageBitmap()
        }.getOrNull()
        return WidgetAppGroup(label, icon, entries.sortedBy { it.label.lowercase() })
    }

    /** Every profile of the device's user (personal, work, private space). */
    private fun profiles(): List<UserHandle> = userManager.userProfiles

    /** The profile [provider] belongs to; the main user if the serial is unknown. */
    private fun userOf(provider: WidgetProvider): UserHandle =
        userManager.getUserForSerialNumber(provider.userSerial) ?: android.os.Process.myUserHandle()

    private fun AppWidgetProviderInfo.toKey(user: UserHandle) =
        WidgetProvider(provider.packageName, provider.className, userManager.getSerialNumberForUser(user))

    private fun WidgetProvider.component() = ComponentName(packageName, className)

    /** Converts a provider's pixel sizes to dp. */
    private fun limitsOf(info: AppWidgetProviderInfo): WidgetLimits {
        val density = context.resources.displayMetrics.density
        fun dp(px: Int) = px / density
        return WidgetLimits(
            minWidth = dp(info.minWidth),
            minHeight = dp(info.minHeight),
            minResizeWidth = dp(info.minResizeWidth),
            minResizeHeight = dp(info.minResizeHeight),
            maxResizeWidth = dp(info.maxResizeWidth),
            maxResizeHeight = dp(info.maxResizeHeight),
            targetCellWidth = info.targetCellWidth,
            targetCellHeight = info.targetCellHeight,
            resizeHorizontal = (info.resizeMode and AppWidgetProviderInfo.RESIZE_HORIZONTAL) != 0,
            resizeVertical = (info.resizeMode and AppWidgetProviderInfo.RESIZE_VERTICAL) != 0,
        )
    }

    companion object {
        /** The host id; fixed so widget ids survive restarts. Never change it. */
        const val HOST_ID = 0x7E55

        /** Request code of the configuration screen, matched in the activity's result callback. */
        const val REQUEST_CONFIGURE = 0x7E56

        private const val ICON_PX = 96

        private const val TAG = "WidgetHost"
    }
}
