// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RichTooltip
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import me.ax4w.tessera.R
import me.ax4w.tessera.colorthemes.BuiltInColorTheme
import me.ax4w.tessera.colorthemes.ColorTheme
import me.ax4w.tessera.colorthemes.CustomColorTheme
import me.ax4w.tessera.colorthemes.CustomColorThemes
import me.ax4w.tessera.colorthemes.PaletteColors
import me.ax4w.tessera.colorthemes.chosenColorTheme

/**
 * The color theme rows of the Colors page: "Use wallpaper colors", and while it is off, the row that
 * leads to the list of color themes ([ColorThemesScreen]), showing the chosen one.
 *
 * @param settings the current settings.
 * @param onChooseTheme opens the color theme list.
 */
@Composable
internal fun ColorThemeSettingItems(settings: LauncherSettings, onChooseTheme: () -> Unit) {
    val viewModel = settingsViewModel()
    SwitchSettingItem(
        title = stringResource(R.string.color_wallpaper_colors),
        supportingText = stringResource(R.string.color_wallpaper_colors_summary),
        checked = settings.useWallpaperColors,
        onCheckedChange = viewModel::setUseWallpaperColors,
    )
    if (!settings.useWallpaperColors) {
        NavigationSettingItem(
            title = stringResource(R.string.color_theme),
            supportingText = settings.chosenColorTheme().displayName(),
            onClick = onChooseTheme,
        )
    }
}

/**
 * The color theme list: the built-in themes, the user's own (each with an edit button), and a row
 * that makes a new one from the chosen theme. Picking a theme applies it at once, so this page itself
 * previews it. The info button in the top bar explains what a color theme can't change.
 *
 * @param onBack called when the back arrow is tapped.
 * @param onEdit opens the editor for the custom theme with this id.
 */
@Composable
internal fun ColorThemesScreen(onBack: () -> Unit, onEdit: (String) -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val dark = isSystemInDarkTheme()
    val chosen = settings.chosenColorTheme()
    val chosenName = chosen.displayName()
    val newName = stringResource(R.string.color_theme_new_name, chosenName)
    SettingsScaffold(
        title = stringResource(R.string.color_themes_title),
        onBack = onBack,
        actions = { ColorThemeLimitsButton() },
    ) {
        SettingsSection(title = stringResource(R.string.color_themes_built_in), modifier = Modifier.selectableGroup()) {
            for (theme in BuiltInColorTheme.entries) {
                ColorThemeRow(
                    name = theme.displayName(),
                    palette = theme.variant(dark),
                    selected = theme.id == chosen.id,
                    onSelect = { viewModel.setColorTheme(theme.id) },
                )
            }
        }
        SettingsSection(title = stringResource(R.string.color_themes_yours), modifier = Modifier.selectableGroup()) {
            for (theme in settings.customColorThemes) {
                ColorThemeRow(
                    name = theme.displayName(),
                    palette = theme.variant(dark),
                    selected = theme.id == chosen.id,
                    onSelect = { viewModel.setColorTheme(theme.id) },
                    onEdit = { onEdit(theme.id) },
                )
            }
            SettingsItem(
                title = stringResource(R.string.color_theme_create),
                supportingText = stringResource(R.string.color_theme_create_summary, chosenName),
                leading = {
                    Box(Modifier.size(SWATCH_WIDTH, SWATCH_HEIGHT), contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_settings_add), contentDescription = null)
                    }
                },
                onClick = {
                    val name = CustomColorThemes.uniqueName(newName, settings.customColorThemes.map { it.name })
                    onEdit(viewModel.createColorTheme(base = chosen, name = name))
                },
            )
        }
        Text(
            text = stringResource(R.string.color_themes_credit),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
        )
    }
}

/**
 * One theme of the list: its swatch, name and radio button, and for the user's own themes an edit
 * button. The whole row selects the theme and is announced as a radio button.
 *
 * @param palette the variant the swatch shows: the one matching the current light/dark theme.
 * @param onEdit opens the editor; null for built-in themes, which can't be edited.
 */
@Composable
private fun ColorThemeRow(
    name: String,
    palette: PaletteColors,
    selected: Boolean,
    onSelect: () -> Unit,
    onEdit: (() -> Unit)? = null,
) {
    SettingsItem(
        title = name,
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onSelect),
        leading = { PaletteSwatch(palette) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (onEdit != null) {
                    IconButton(onClick = onEdit) {
                        Icon(painterResource(R.drawable.ic_settings_edit), stringResource(R.string.color_theme_edit, name))
                    }
                }
                RadioButton(selected = selected, onClick = null)
            }
        },
    )
}

/**
 * The info button of the theme list's top bar. Tapping it shows a tooltip that says what a color
 * theme changes and why the rest of the system keeps the wallpaper colors; it stays until dismissed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ColorThemeLimitsButton() {
    val state = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = {
            RichTooltip(title = { Text(stringResource(R.string.color_themes_limits_title)) }) {
                Text(stringResource(R.string.color_themes_limits))
            }
        },
        state = state,
    ) {
        IconButton(onClick = { scope.launch { state.show() } }) {
            Icon(painterResource(R.drawable.ic_applist_info), stringResource(R.string.color_themes_limits_button))
        }
    }
}

/** Width of a theme swatch. */
private val SWATCH_WIDTH = 56.dp

/** Height of a theme swatch. */
private val SWATCH_HEIGHT = 40.dp

/** Corner radius of a theme swatch. */
private val SWATCH_CORNER_RADIUS = 12.dp

/** Diameter of an accent dot on a swatch. */
private val SWATCH_DOT_SIZE = 12.dp

/**
 * A small card in a palette's background with a dot per tile color, so themes can be told apart at a
 * glance. Decorative: the row it sits in names the theme.
 */
@Composable
internal fun PaletteSwatch(palette: PaletteColors, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(SWATCH_CORNER_RADIUS)
    Row(
        modifier = modifier
            .size(SWATCH_WIDTH, SWATCH_HEIGHT)
            .clip(shape)
            .background(Color(palette.background))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape),
        horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (accent in listOf(palette.primary, palette.secondary, palette.tertiary)) {
            Box(Modifier.size(SWATCH_DOT_SIZE).background(Color(accent), CircleShape))
        }
    }
}

/** The theme drawn while wallpaper colors are off. */
internal fun LauncherSettings.chosenColorTheme(): ColorTheme = chosenColorTheme(colorTheme, customColorThemes)

/** The name of this theme as listed: a built-in theme's proper name, or what the user called theirs. */
@Composable
internal fun ColorTheme.displayName(): String = when (this) {
    is BuiltInColorTheme -> stringResource(nameRes())
    is CustomColorTheme -> name.ifBlank { stringResource(R.string.color_theme_untitled) }
}

/** The proper name of this built-in theme. */
@StringRes
private fun BuiltInColorTheme.nameRes(): Int = when (this) {
    BuiltInColorTheme.Catppuccin -> R.string.color_theme_catppuccin
    BuiltInColorTheme.Everforest -> R.string.color_theme_everforest
    BuiltInColorTheme.Gruvbox -> R.string.color_theme_gruvbox
    BuiltInColorTheme.Monochrome -> R.string.color_theme_monochrome
    BuiltInColorTheme.Nord -> R.string.color_theme_nord
    BuiltInColorTheme.RosePine -> R.string.color_theme_rose_pine
    BuiltInColorTheme.Solarized -> R.string.color_theme_solarized
    BuiltInColorTheme.TokyoNight -> R.string.color_theme_tokyo_night
}
