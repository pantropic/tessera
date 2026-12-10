// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import me.ax4w.tessera.R

private const val TAG = "Changelog"

/** Folder of the bundled changelogs in the app's assets. */
private const val CHANGELOG_ASSETS = "changelogs"

/** The version names file inside [CHANGELOG_ASSETS]. */
private const val VERSION_NAMES = "versions.properties"

/**
 * The "What's new" page: every release's notes, newest first, the same text as on the store and the
 * release page, for people who update through Obtainium and never see either.
 *
 * @param onBack called when the back arrow is tapped.
 */
@Composable
internal fun ChangelogScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val entries by produceState(emptyList<ChangelogEntry>(), context) { value = context.loadChangelog() }
    SettingsScaffold(title = stringResource(R.string.settings_changelog), onBack = onBack) {
        entries.forEach { entry ->
            SettingsSection(title = stringResource(R.string.settings_changelog_version, entry.versionName)) {
                entry.notes.forEach { SettingsItem(title = it) }
            }
        }
    }
}

/** Reads the bundled changelogs ([changelogEntries]) on an IO thread; empty if they are missing. */
private suspend fun Context.loadChangelog(): List<ChangelogEntry> = withContext(Dispatchers.IO) {
    try {
        val files = assets.list(CHANGELOG_ASSETS).orEmpty()
        val texts = files.mapNotNull { name ->
            changelogVersionCode(name)?.let { code -> code to readAsset("$CHANGELOG_ASSETS/$name") }
        }.toMap()
        val names = if (VERSION_NAMES in files) parseVersionNames(readAsset("$CHANGELOG_ASSETS/$VERSION_NAMES")) else emptyMap()
        changelogEntries(texts, names)
    } catch (e: IOException) {
        Log.w(TAG, "Could not read the changelogs", e)
        emptyList()
    }
}

/** The text of the asset at [path]. */
private fun Context.readAsset(path: String): String = assets.open(path).bufferedReader().use { it.readText() }
