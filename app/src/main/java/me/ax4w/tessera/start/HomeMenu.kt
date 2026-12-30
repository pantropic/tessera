// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

/** The sheet a long press on empty home space opens. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HomeMenu(
    onDismiss: () -> Unit,
    onWallpaper: () -> Unit,
    onWidgets: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = modifier) {
        val pick = { action: () -> Unit ->
            onDismiss()
            action()
        }
        HomeMenuRow(R.drawable.ic_home_wallpaper, R.string.home_menu_wallpaper) { pick(onWallpaper) }
        HomeMenuRow(R.drawable.ic_tile_widget, R.string.home_menu_widgets) { pick(onWidgets) }
        HomeMenuRow(R.drawable.ic_tile_settings, R.string.home_menu_settings) { pick(onSettings) }
    }
}

@Composable
private fun HomeMenuRow(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(stringResource(label), style = MaterialTheme.typography.titleMedium) },
        leadingContent = { Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.padding(horizontal = 12.dp).clip(MaterialTheme.shapes.extraLarge).clickable(onClick = onClick),
    )
}
