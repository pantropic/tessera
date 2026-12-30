// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import me.ax4w.tessera.R

/** The Colors page's choices for the search bar: its fill and, for the colored fills, its color. */
@Composable
internal fun SearchBarColorItems(settings: LauncherSettings, viewModel: SettingsViewModel) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val themeColor = MaterialTheme.colorScheme.primaryContainer.toArgb()
    SingleChoiceSettingItem(
        title = stringResource(R.string.settings_search_bar_style),
        options = SearchBarStyle.entries,
        selected = settings.searchBarStyle,
        onSelect = viewModel::setSearchBarStyle,
        label = { stringResource(it.labelRes()) },
    )
    if (settings.searchBarStyle != SearchBarStyle.Frosted) {
        SwitchSettingItem(
            title = stringResource(R.string.settings_search_bar_own_color),
            checked = settings.searchBarColor != null,
            onCheckedChange = { own -> viewModel.setSearchBarColor(themeColor.takeIf { own }) },
        )
        if (settings.searchBarColor != null) {
            NavigationSettingItem(title = stringResource(R.string.settings_search_bar_color), onClick = { picking = true })
        }
    }
    if (picking) {
        ColorPickerDialog(
            title = stringResource(R.string.settings_search_bar_color),
            initial = settings.searchBarColor ?: themeColor,
            onDismiss = { picking = false },
            onPick = {
                viewModel.setSearchBarColor(it)
                picking = false
            },
        )
    }
}

@StringRes
private fun SearchBarStyle.labelRes(): Int = when (this) {
    SearchBarStyle.Frosted -> R.string.settings_search_bar_frosted
    SearchBarStyle.Tinted -> R.string.settings_search_bar_tinted
    SearchBarStyle.Solid -> R.string.settings_search_bar_solid
}

/** The short name of this choice on its button. */
@StringRes
internal fun HomeSearch.labelRes(): Int = when (this) {
    HomeSearch.Off -> R.string.settings_home_search_off
    HomeSearch.Bar -> R.string.settings_home_search_bar
    HomeSearch.ButtonLeft -> R.string.settings_home_search_left
    HomeSearch.ButtonRight -> R.string.settings_home_search_right
}

/** What this choice shows on the home screen. */
@StringRes
internal fun HomeSearch.summaryRes(): Int = when (this) {
    HomeSearch.Off -> R.string.settings_home_search_off_summary
    HomeSearch.Bar -> R.string.settings_home_search_bar_summary
    HomeSearch.ButtonLeft -> R.string.settings_home_search_left_summary
    HomeSearch.ButtonRight -> R.string.settings_home_search_right_summary
}
