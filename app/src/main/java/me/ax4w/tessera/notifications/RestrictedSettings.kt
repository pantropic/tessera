// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.notifications

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R
import me.ax4w.tessera.ui.openAppInfo

/** First API level with "restricted settings" for apps that did not come from a store. */
private const val TIRAMISU = 33

/**
 * Packages of app stores whose installs Android does not restrict. Deliberately short: a store
 * missing here only means the hint is shown to someone who does not need it.
 */
private val TRUSTED_INSTALLERS = setOf(
    "com.android.vending", // Google Play
    "com.sec.android.app.samsungapps", // Samsung Galaxy Store
    "com.amazon.venezia", // Amazon Appstore
    "com.huawei.appmarket", // Huawei AppGallery
    "com.xiaomi.mipicks", // Xiaomi GetApps
    "com.heytap.market", // OPPO App Market
)

/**
 * Whether Android may block enabling notification access ("Restricted setting") for an app
 * installed on API level [sdk] by [installer].
 *
 * Android 13 and newer restrict accessibility and notification listener access of apps that were
 * not installed by a store, including ones installed by a file manager, adb, or a client such as
 * F-Droid on some ROMs.
 *
 * @param installer the package that installed the app, or null if unknown (adb, some sideloads).
 */
fun mayHaveRestrictedSettings(sdk: Int, installer: String?): Boolean =
    sdk >= TIRAMISU && installer !in TRUSTED_INSTALLERS

/** [mayHaveRestrictedSettings] for this app on this device. */
fun Context.mayHaveRestrictedSettings(): Boolean {
    val installer = runCatching { packageManager.getInstallSourceInfo(packageName).installingPackageName }.getOrNull()
    return mayHaveRestrictedSettings(Build.VERSION.SDK_INT, installer)
}

/**
 * Whether the restricted-settings hint applies to this install; computed once per composition.
 * Show [RestrictedSettingsHint] wherever the user is sent to the notification access screen.
 */
@Composable
fun rememberMayHaveRestrictedSettings(): Boolean {
    val context = LocalContext.current
    return remember(context) { context.mayHaveRestrictedSettings() }
}

/**
 * The hint for a user who finds "Restricted setting" on the notification access screen: what to do
 * in App info, with a button that opens it. Shown only where [rememberMayHaveRestrictedSettings] is true.
 */
@Composable
fun RestrictedSettingsHint(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Column(modifier) {
        Text(
            text = stringResource(R.string.restricted_settings_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // No start padding, so the label lines up with the text above instead of sitting inset.
        TextButton(onClick = { context.openAppInfo() }, contentPadding = PaddingValues(end = 12.dp, top = 8.dp, bottom = 8.dp)) {
            Text(stringResource(R.string.restricted_settings_open_app_info))
        }
    }
}
