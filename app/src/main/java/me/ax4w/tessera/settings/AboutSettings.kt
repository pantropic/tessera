// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import me.ax4w.tessera.R
import me.ax4w.tessera.ui.startActivitySafely

/** External addresses linked from the About page. */
private object SettingsLinks {
    /** Required attribution target for Open-Meteo weather data (CC BY 4.0). */
    const val OPEN_METEO = "https://open-meteo.com/"

    /** Public repository on GitLab; the other project links derive from it. */
    const val REPOSITORY = "https://gitlab.com/tessera-foss/tessera"

    /** Where users report problems. */
    const val NEW_ISSUE = "$REPOSITORY/-/issues/new"
}

/**
 * The About page: version, what's new, license, the open-source libraries, the weather data credit,
 * and links to the source code and the issue tracker.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onOpenChangelog opens the release notes ("What's new").
 * @param onOpenLibraries opens the open-source libraries list.
 */
@Composable
internal fun AboutSettingsScreen(onBack: () -> Unit, onOpenChangelog: () -> Unit, onOpenLibraries: () -> Unit) {
    val context = LocalContext.current
    val versionName = remember(context) { context.versionName() }
    SettingsTopicScreen(SettingsPage.About, onBack) {
        SettingsItem(title = stringResource(R.string.settings_version), supportingText = versionName)
        NavigationSettingItem(
            title = stringResource(R.string.settings_changelog),
            supportingText = stringResource(R.string.settings_changelog_summary),
            onClick = onOpenChangelog,
        )
        SettingsItem(
            title = stringResource(R.string.settings_license),
            supportingText = stringResource(R.string.settings_license_summary),
        )
        NavigationSettingItem(
            title = stringResource(R.string.settings_libraries),
            supportingText = stringResource(R.string.settings_libraries_summary),
            onClick = onOpenLibraries,
        )
        OpenMeteoCreditItem(onClick = { context.openUrl(SettingsLinks.OPEN_METEO) })
        NavigationSettingItem(
            title = stringResource(R.string.settings_source_code),
            supportingText = stringResource(R.string.settings_source_code_summary),
            trailingIcon = R.drawable.ic_settings_open_in_new,
            onClick = { context.openUrl(SettingsLinks.REPOSITORY) },
        )
        NavigationSettingItem(
            title = stringResource(R.string.settings_report_problem),
            // Shown so users can paste the versions into their report.
            supportingText = stringResource(R.string.settings_report_problem_summary, versionName, Build.VERSION.RELEASE),
            trailingIcon = R.drawable.ic_settings_open_in_new,
            onClick = { context.openUrl(SettingsLinks.NEW_ISSUE) },
        )
    }
}

/** Opens [url] in the user's browser. */
private fun Context.openUrl(url: String) {
    startActivitySafely(Intent(Intent.ACTION_VIEW, url.toUri()))
}

/** The app's version name as declared in the build, or an empty string if unavailable. */
@Suppress("DEPRECATION") // The flags overload needs API 33; the int overload works from API 31.
internal fun Context.versionName(): String =
    runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty()
