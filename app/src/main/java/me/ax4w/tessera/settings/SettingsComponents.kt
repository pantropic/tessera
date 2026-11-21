// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

private val SectionCornerRadius = 24.dp

/** Gap between the items of a section; lets the screen background show through as a hairline. */
private val ItemSpacing = 2.dp

/**
 * A titled group of settings items on rounded cards, like the system settings.
 *
 * @param title section header, shown in the primary color; null for a section without a header
 *   (e.g. the only section of a page whose title already says it all).
 * @param content the items; use [SettingsItem], [SwitchSettingItem] or [NavigationSettingItem].
 */
@Composable
fun SettingsSection(
    title: String?,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp),
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(ItemSpacing),
            modifier = Modifier.clip(RoundedCornerShape(SectionCornerRadius)),
            content = content,
        )
    }
}

/**
 * The base settings row: a title with optional supporting text and trailing content.
 *
 * @param title main text of the row.
 * @param supportingText optional second line.
 * @param onClick makes the whole row clickable; null for a purely informational row.
 * @param trailing optional content at the end of the row.
 */
@Composable
fun SettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    ListItem(
        modifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier,
        supportingContent = supportingText?.let { { Text(it) } },
        trailingContent = trailing,
        colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Text(title)
    }
}

/**
 * A row with a [Switch]; the whole row toggles and is announced as a switch.
 *
 * @param title main text of the row.
 * @param checked current state.
 * @param onCheckedChange called with the new state when the row is tapped.
 * @param supportingText optional explanation under the title.
 */
@Composable
fun SwitchSettingItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
) {
    SettingsItem(
        title = title,
        supportingText = supportingText,
        modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
        trailing = { Switch(checked = checked, onCheckedChange = null) },
    )
}

/**
 * A row that leads somewhere else: another screen or an external link.
 *
 * @param title main text of the row.
 * @param onClick called when the row is tapped.
 * @param supportingText optional second line.
 * @param trailingIcon icon at the end of the row; a chevron by default, use
 *   [R.drawable.ic_settings_open_in_new] for links that leave the app.
 */
@Composable
fun NavigationSettingItem(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    @DrawableRes trailingIcon: Int = R.drawable.ic_settings_chevron_right,
) {
    SettingsItem(
        title = title,
        supportingText = supportingText,
        onClick = onClick,
        modifier = modifier,
        trailing = { Icon(painterResource(trailingIcon), contentDescription = null) },
    )
}
