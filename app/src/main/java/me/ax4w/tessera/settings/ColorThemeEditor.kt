// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import me.ax4w.tessera.R
import me.ax4w.tessera.colorthemes.ColorMath
import me.ax4w.tessera.colorthemes.CustomColorTheme
import me.ax4w.tessera.colorthemes.PaletteColors
import me.ax4w.tessera.colorthemes.PaletteSlot
import me.ax4w.tessera.tiles.TileColorRole
import me.ax4w.tessera.tiles.colors
import me.ax4w.tessera.ui.theme.toColorScheme

/**
 * The editor of one custom color theme: its name, a preview, and its seven colors for light and for
 * dark (one at a time), each opening the [ColorPickerDialog]. Every change is stored at once; while
 * the theme is the chosen one, the whole settings UI recolors with it.
 *
 * @param themeId the custom theme to edit. A theme that was just created is stored a moment after
 *   this page opens, so the page stays empty until it appears.
 * @param onBack called when the back arrow is tapped, and after the theme is deleted.
 */
@Composable
internal fun ColorThemeEditorScreen(themeId: String?, onBack: () -> Unit) {
    val viewModel = settingsViewModel()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val theme = settings.customColorThemes.firstOrNull { it.id == themeId }
    SettingsScaffold(title = stringResource(R.string.color_theme_editor_title), onBack = onBack) {
        if (theme != null) {
            ColorThemeEditor(
                theme = theme,
                onSave = viewModel::saveColorTheme,
                onDelete = {
                    viewModel.deleteColorTheme(theme.id)
                    onBack()
                },
            )
        }
    }
}

/** The body of [ColorThemeEditorScreen] for a stored [theme]. */
@Composable
private fun ColorThemeEditor(theme: CustomColorTheme, onSave: (CustomColorTheme) -> Unit, onDelete: () -> Unit) {
    var name by rememberSaveable(theme.id) { mutableStateOf(theme.name) }
    val systemDark = isSystemInDarkTheme()
    var editDark by rememberSaveable(theme.id) { mutableStateOf(systemDark) }
    var picking by rememberSaveable { mutableStateOf<PaletteSlot?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val palette = theme.variant(editDark)
    // The typed name always goes along, so a color stored before the name reached the store can't undo it.
    val update = { colors: PaletteColors ->
        onSave(if (editDark) theme.copy(name = name, dark = colors) else theme.copy(name = name, light = colors))
    }

    SettingsSection(title = null) {
        ThemePreview(palette, dark = editDark)
        Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).padding(16.dp)) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    onSave(theme.copy(name = it))
                },
                label = { Text(stringResource(R.string.color_theme_name)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth(),
            )
        }
        SingleChoiceSettingItem(
            title = stringResource(R.string.color_theme_variant),
            supportingText = stringResource(R.string.color_theme_variant_summary),
            options = listOf(false, true),
            selected = editDark,
            onSelect = { editDark = it },
            label = { stringResource(if (it) R.string.color_theme_variant_dark else R.string.color_theme_variant_light) },
        )
    }
    SettingsSection(title = stringResource(R.string.color_theme_colors)) {
        if (palette.hasLowTextContrast) {
            SettingsItem(
                title = stringResource(R.string.color_theme_low_contrast),
                leading = {
                    Icon(
                        painterResource(R.drawable.ic_applist_info),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
            )
        }
        for (slot in PaletteSlot.entries) {
            val hex = ColorMath.toHex(palette[slot])
            SettingsItem(
                title = stringResource(slot.titleRes()),
                supportingText = stringResource(slot.summaryRes()),
                leading = { ColorDot(palette[slot]) },
                trailing = { Text(hex, style = MaterialTheme.typography.labelLarge) },
                onClick = { picking = slot },
            )
        }
    }
    SettingsSection(title = null, modifier = Modifier.padding(top = 16.dp)) {
        SettingsItem(
            title = stringResource(R.string.color_theme_delete),
            onClick = { confirmDelete = true },
        )
    }

    picking?.let { slot ->
        ColorPickerDialog(
            title = stringResource(slot.titleRes()),
            initial = palette[slot],
            onDismiss = { picking = null },
            onPick = {
                update(palette.with(slot, it))
                picking = null
            },
        )
    }
    if (confirmDelete) {
        val shownName = theme.copy(name = name).displayName()
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(stringResource(R.string.color_theme_delete_title, shownName)) },
            confirmButton = {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.color_theme_delete_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.color_theme_dialog_cancel)) }
            },
        )
    }
}

/** Shape of the preview card; it is framed, as its background may match the page's. */
private val PreviewShape = RoundedCornerShape(24.dp)

/** Corner radius of the preview's tiles, like a small tile's. */
private val PREVIEW_TILE_CORNER_RADIUS = 16.dp

/**
 * A small start screen in [palette]'s colors, whichever variant is being edited: the three tile colors
 * exactly as tiles use them ([TileColorRole]), text, muted text and a switch in the accent. Announced
 * as one image.
 */
@Composable
private fun ThemePreview(palette: PaletteColors, dark: Boolean) {
    val description = stringResource(if (dark) R.string.color_theme_preview_dark else R.string.color_theme_preview_light)
    val scheme = remember(palette) { palette.toColorScheme() }
    // The card and frame belong to the page, so they are read before the preview's own theme applies.
    val card = MaterialTheme.colorScheme.surfaceContainer
    val frame = MaterialTheme.colorScheme.outlineVariant
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography, shapes = MaterialTheme.shapes) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(card)
                .padding(16.dp)
                .clip(PreviewShape)
                .background(scheme.background)
                .border(1.dp, frame, PreviewShape)
                .clearAndSetSemantics { contentDescription = description }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (role in TileColorRole.entries) {
                    val colors = role.colors()
                    Box(
                        Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .background(colors.container, RoundedCornerShape(PREVIEW_TILE_CORNER_RADIUS))
                            .padding(12.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.color_theme_preview_tile),
                            color = colors.content,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.align(Alignment.BottomStart),
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.color_theme_preview_text),
                        color = scheme.onBackground,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(
                        text = stringResource(R.string.color_theme_preview_muted),
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
                Switch(checked = true, onCheckedChange = null)
            }
        }
    }
}

/** Diameter of a color's dot in the editor's list. */
private val COLOR_DOT_SIZE = 40.dp

/** A round sample of [color], outlined so a color close to the card's own still shows. Decorative. */
@Composable
private fun ColorDot(color: Int) {
    Box(
        Modifier
            .size(COLOR_DOT_SIZE)
            .background(Color(color), CircleShape)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
    )
}

/** Name of this color in the editor's list. */
@StringRes
private fun PaletteSlot.titleRes(): Int = when (this) {
    PaletteSlot.Background -> R.string.color_slot_background
    PaletteSlot.Text -> R.string.color_slot_text
    PaletteSlot.MutedText -> R.string.color_slot_muted_text
    PaletteSlot.Primary -> R.string.color_slot_primary
    PaletteSlot.Secondary -> R.string.color_slot_secondary
    PaletteSlot.Tertiary -> R.string.color_slot_tertiary
    PaletteSlot.Error -> R.string.color_slot_error
}

/** Where Tessera uses this color, under its name in the editor. */
@StringRes
private fun PaletteSlot.summaryRes(): Int = when (this) {
    PaletteSlot.Background -> R.string.color_slot_background_summary
    PaletteSlot.Text -> R.string.color_slot_text_summary
    PaletteSlot.MutedText -> R.string.color_slot_muted_text_summary
    PaletteSlot.Primary -> R.string.color_slot_primary_summary
    PaletteSlot.Secondary -> R.string.color_slot_secondary_summary
    PaletteSlot.Tertiary -> R.string.color_slot_tertiary_summary
    PaletteSlot.Error -> R.string.color_slot_error_summary
}
