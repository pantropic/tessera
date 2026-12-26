// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.applist.AppSearchField

/**
 * The main settings page: a search field over every setting, and below it the topics in their groups, or the
 * matching settings while something is typed. Back clears the search first.
 *
 * @param query the text in the search field.
 * @param onQueryChange called with the new text on every edit.
 * @param onBack called when the back arrow is tapped.
 * @param onOpen opens a topic page.
 * @param onOpenResult opens the page of a found setting and points at its row.
 */
@Composable
internal fun SettingsMainScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    onOpen: (SettingsPage) -> Unit,
    onOpenResult: (SettingsRow) -> Unit,
) {
    val searching = query.isNotBlank()
    BackHandler(enabled = searching) { onQueryChange("") }
    val settings by settingsViewModel().settings.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val results = remember(query, resources) { searchSettings(SETTINGS_INDEX, query) { it.searchableText(resources) } }
    SettingsScaffold(title = stringResource(R.string.settings_screen_title), onBack = onBack) {
        AppSearchField(
            query = query,
            onQueryChange = onQueryChange,
            onClear = { onQueryChange("") },
            onGo = { results.firstOrNull()?.let { onOpenResult(it.target(settings)) } },
            hint = stringResource(R.string.settings_search_hint),
            modifier = Modifier.padding(vertical = 8.dp),
        )
        when {
            !searching -> TopicGroups(onOpen)
            results.isEmpty() -> CenteredMessage { MessageText(R.string.settings_search_empty) }
            else -> SettingsSection(title = null, modifier = Modifier.padding(top = 8.dp)) {
                for (entry in results) {
                    NavigationSettingItem(
                        title = stringResource(entry.title),
                        supportingText = entry.place(),
                        onClick = { onOpenResult(entry.target(settings)) },
                    )
                }
            }
        }
    }
}

/** The topics in their groups, each with a short line of what it holds. */
@Composable
private fun ColumnScope.TopicGroups(onOpen: (SettingsPage) -> Unit) {
    for (group in SettingsGroup.entries) {
        SettingsSection(title = stringResource(group.titleRes())) {
            for (topic in group.topics) {
                NavigationSettingItem(
                    title = stringResource(topic.titleRes()),
                    supportingText = topic.summaryRes()?.let { stringResource(it) },
                    onClick = { onOpen(topic) },
                )
            }
        }
    }
}

/** What this entry is found by, in the user's language. */
private fun SettingsEntry.searchableText(resources: Resources) = SearchableText(
    title = resources.getString(title),
    keywords = keywords?.let(resources::getString).orEmpty(),
    summary = summary?.let(resources::getString).orEmpty(),
)

/** Where this entry is, for the line under its title: the pages leading to it; a topic shows its summary. */
@Composable
private fun SettingsEntry.place(): String? {
    if (title == page.titleRes() && page.parent == SettingsPage.Main) return summary?.let { stringResource(it) }
    val pages = generateSequence(page) { it.parent }.takeWhile { it != SettingsPage.Main }.toList().asReversed()
    // The switch that a page is named after is not inside a page of the same name.
    val shown = if (title == page.titleRes()) pages.dropLast(1) else pages
    var path = stringResource(shown.first().titleRes())
    for (next in shown.drop(1)) path = stringResource(R.string.settings_search_path, path, stringResource(next.titleRes()))
    return path
}

/** The heading of this group. */
@StringRes
private fun SettingsGroup.titleRes(): Int = when (this) {
    SettingsGroup.Look -> R.string.settings_group_look
    SettingsGroup.HomeScreen -> R.string.settings_group_home_screen
    SettingsGroup.OnTiles -> R.string.settings_group_on_tiles
    SettingsGroup.Tessera -> R.string.settings_group_tessera
}
