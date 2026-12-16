// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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
import me.ax4w.tessera.colorthemes.SeedColors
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
 * The color theme list: the built-in themes, the user's own (each with an edit button), and rows that
 * make a new one: a copy of the chosen theme, or one made from a picked color or a photo's main colors
 * ([SeedColors]). Each opens the editor on the new theme. Picking a theme applies it at once, so this page itself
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
    val colorName = stringResource(R.string.color_theme_color_name)
    val photoName = stringResource(R.string.color_theme_photo_name)
    val photoFailed = stringResource(R.string.color_theme_photo_failed)
    val uniqueName = { base: String -> CustomColorThemes.uniqueName(base, settings.customColorThemes.map { it.name }) }
    var pickingColor by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // The system photo picker: no permission needed, and only the one chosen photo is shared with Tessera.
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val seeds = readPhotoPixels(context, uri)?.let(SeedColors::fromPixels).orEmpty()
            if (seeds.isEmpty()) {
                snackbar.showSnackbar(photoFailed)
            } else {
                onEdit(viewModel.createColorTheme(seeds = seeds, name = uniqueName(photoName)))
            }
        }
    }
    if (pickingColor) {
        ColorPickerDialog(
            title = stringResource(R.string.color_theme_pick_title),
            initial = chosen.variant(dark).primary,
            onDismiss = { pickingColor = false },
            onPick = {
                pickingColor = false
                onEdit(viewModel.createColorTheme(seeds = listOf(it), name = uniqueName(colorName)))
            },
        )
    }
    SettingsScaffold(
        title = stringResource(R.string.color_themes_title),
        onBack = onBack,
        snackbarHost = { SnackbarHost(snackbar) },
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
            CreateThemeRow(
                title = stringResource(R.string.color_theme_create, chosenName),
                supportingText = stringResource(R.string.color_theme_create_summary),
                icon = R.drawable.ic_settings_add,
                onClick = { onEdit(viewModel.createColorTheme(base = chosen, name = uniqueName(newName))) },
            )
            CreateThemeRow(
                title = stringResource(R.string.color_theme_from_color),
                supportingText = stringResource(R.string.color_theme_from_color_summary),
                icon = R.drawable.ic_settings_palette,
                onClick = { pickingColor = true },
            )
            CreateThemeRow(
                title = stringResource(R.string.color_theme_from_photo),
                supportingText = stringResource(R.string.color_theme_from_photo_summary),
                icon = R.drawable.ic_tile_photos,
                onClick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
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
 * A row of the user's themes that makes a new one, with an [icon] where the other rows show a swatch.
 *
 * @param onClick makes the theme, or first asks for what to make it from.
 */
@Composable
private fun CreateThemeRow(title: String, supportingText: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    SettingsItem(
        title = title,
        supportingText = supportingText,
        leading = {
            Box(Modifier.size(SWATCH_WIDTH, SWATCH_HEIGHT), contentAlignment = Alignment.Center) {
                Icon(painterResource(icon), contentDescription = null)
            }
        },
        onClick = onClick,
    )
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
