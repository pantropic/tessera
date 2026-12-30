// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R
import me.ax4w.tessera.settings.TileColorSource
import me.ax4w.tessera.tiles.TileColorChoice
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.tiles.colors
import me.ax4w.tessera.ui.appContainer

/**
 * The toolbar button that gives [tile] a color of its own: like the other tiles, the theme's, one of the
 * user's [ownColors] or, for an app, the app's. [onChoose] gets null for following the settings.
 */
@Composable
internal fun TileColorButton(tile: StartTileUi, ownColors: List<Int>, onChoose: (TileColorChoice?) -> Unit) {
    var open by remember(tile.tile.id) { mutableStateOf(false) }
    Box {
        ToolbarButton(R.drawable.ic_settings_palette, R.string.tile_color_action) { open = true }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            val app = (tile.tile.kind as? TileKind.App)?.app
            // A color of the user's that is gone counts as none.
            val current = tile.tile.color?.takeIf { it.source != TileColorSource.Custom || it.slot in ownColors.indices }

            @Composable
            fun choice(label: String, choice: TileColorChoice?, sample: Color?) = DropdownMenuItem(
                text = { Text(label) },
                onClick = {
                    open = false
                    onChoose(choice)
                },
                modifier = Modifier.semantics { selected = choice == current },
                leadingIcon = {
                    Box(Modifier.size(24.dp).background(sample ?: Color.Transparent, CircleShape))
                },
                trailingIcon = if (choice == current) {
                    { Icon(painterResource(R.drawable.ic_tile_check), contentDescription = null) }
                } else {
                    null
                },
            )

            choice(stringResource(R.string.tile_color_automatic), null, sample = null)
            choice(
                stringResource(R.string.settings_color_source_theme),
                TileColorChoice(TileColorSource.Theme),
                tile.colorRole.colors().container,
            )
            ownColors.forEachIndexed { index, color ->
                choice(
                    stringResource(R.string.settings_custom_color_number, index + 1),
                    TileColorChoice(TileColorSource.Custom, index),
                    Color(color),
                )
            }
            if (app != null) {
                val icons = appContainer().appRepository.icons
                val brand by produceState<Int?>(null, app) { value = icons.brandColor(app) }
                choice(
                    stringResource(R.string.tile_color_app),
                    TileColorChoice(TileColorSource.Apps),
                    brand?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
