// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.settings

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import me.ax4w.tessera.R
import me.ax4w.tessera.motion.animationDelay

private val SECTION_CORNER_RADIUS = 24.dp

/**
 * The title of the setting a search result just opened, or null: its [SettingsItem] scrolls into view and
 * lights up for a moment. A CompositionLocal because every row of every page may be the one, and passing it
 * through all of them would only be noise.
 */
internal val LocalFoundSetting = compositionLocalOf<String?> { null }

/** How long a found row waits before it scrolls into view, so its page has slid in. */
private const val FOUND_DELAY_MILLIS = 250L

/** How long a found row stays lit. */
private const val FOUND_HOLD_MILLIS = 900L

/** Gap between the items of a section; lets the screen background show through as a hairline. */
private val ITEM_SPACING = 2.dp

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
                modifier = Modifier
                    .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 8.dp)
                    .semantics { heading() },
            )
        }
        Column(
            verticalArrangement = Arrangement.spacedBy(ITEM_SPACING),
            modifier = Modifier.clip(RoundedCornerShape(SECTION_CORNER_RADIUS)),
            content = content,
        )
    }
}

/**
 * [rows] as one group that looks like a [SettingsSection], composed only as they scroll into view: for a
 * [LazySettingsScaffold] with a row per app.
 *
 * @param key a stable, saveable key of a row.
 */
fun <T> LazyListScope.settingsRows(rows: List<T>, key: (T) -> Any, row: @Composable (T) -> Unit) {
    itemsIndexed(rows, key = { _, item -> key(item) }) { index, item ->
        val top = if (index == 0) SECTION_CORNER_RADIUS else 0.dp
        val bottom = if (index == rows.lastIndex) SECTION_CORNER_RADIUS else 0.dp
        Box(
            Modifier
                .padding(top = if (index == 0) 0.dp else ITEM_SPACING)
                .clip(RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)),
        ) { row(item) }
    }
}

/**
 * The base settings row: a title with optional supporting text and trailing content.
 *
 * @param title main text of the row.
 * @param supportingText optional second line.
 * @param onClick makes the whole row clickable; null for a purely informational row.
 * @param leading optional content at the start of the row, e.g. a thumbnail.
 * @param trailing optional content at the end of the row.
 * @param verticalAlignment how the leading and trailing controls align with the text block.
 * @param belowContent optional content under the supporting text, e.g. a control that needs the
 *   full row width.
 */
@Composable
fun SettingsItem(
    title: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    onClick: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    verticalAlignment: Alignment.Vertical = ListItemDefaults.verticalAlignment(),
    belowContent: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    val highlight = remember { Animatable(0f) }
    val place = remember { BringIntoViewRequester() }
    if (LocalFoundSetting.current == title) {
        LaunchedEffect(Unit) {
            animationDelay(FOUND_DELAY_MILLIS)
            place.bringIntoView()
            highlight.animateTo(1f)
            delay(FOUND_HOLD_MILLIS)
            highlight.animateTo(0f)
        }
    }
    val shownModifier = modifier.bringIntoViewRequester(place)
    ListItem(
        modifier = if (onClick != null) shownModifier.clickable(role = Role.Button, onClick = onClick) else shownModifier,
        supportingContent = if (supportingText == null && belowContent == null) {
            null
        } else {
            {
                Column {
                    supportingText?.let { Text(it) }
                    belowContent?.invoke()
                }
            }
        },
        leadingContent = leading,
        trailingContent = trailing,
        verticalAlignment = verticalAlignment,
        colors = ListItemDefaults.colors(
            containerColor = lerp(colors.surfaceContainer, colors.secondaryContainer, highlight.value),
            contentColor = lerp(colors.onSurface, colors.onSecondaryContainer, highlight.value),
            supportingContentColor = lerp(colors.onSurfaceVariant, colors.onSecondaryContainer, highlight.value),
        ),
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
        verticalAlignment = Alignment.CenterVertically,
    )
}

/**
 * A row for choosing one of a few short [options]: title and explanation on top and a Material 3
 * single-choice segmented button row below.
 *
 * Segmented buttons suit two to five short labels and show every option at once. The row itself
 * is not clickable; each segment is announced as a radio button by the segmented button.
 *
 * @param title main text of the row.
 * @param options the choices, in display order.
 * @param selected the currently selected option.
 * @param onSelect called with the option the user picked.
 * @param label short text of an option.
 * @param supportingText optional explanation, e.g. of the selected option.
 * @param glyph optional picture of an option, such as a color swatch. Segments then show it in place
 *   of the [label], which stays what screen readers announce; stacked rows show both.
 * @param labelBesideGlyph whether segments show the [label] beside the [glyph] too; only for very short labels.
 */
@Composable
fun <T> SingleChoiceSettingItem(
    title: String,
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    glyph: (@Composable (T) -> Unit)? = null,
    labelBesideGlyph: Boolean = false,
) {
    SettingsItem(
        title = title,
        supportingText = supportingText,
        modifier = modifier,
        belowContent = {
            if (LocalDensity.current.fontScale >= STACKED_FONT_SCALE) {
                StackedChoice(options, selected, onSelect, label, glyph)
            } else {
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                    options.forEachIndexed { index, option ->
                        SegmentedButton(
                            selected = option == selected,
                            onClick = { onSelect(option) },
                            shape = SegmentedButtonDefaults.itemShape(index, options.size),
                        ) {
                            val name = label(option)
                            when {
                                glyph == null -> Text(name, maxLines = 1)
                                labelBesideGlyph -> Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    glyph(option)
                                    Text(name, maxLines = 1)
                                }
                                else -> Box(Modifier.semantics { contentDescription = name }) { glyph(option) }
                            }
                        }
                    }
                }
            }
        },
    )
}

/** From this font scale on, a segmented button's one-line label would no longer fit, so choices are stacked. */
private const val STACKED_FONT_SCALE = 1.5f

/**
 * The choices of [SingleChoiceSettingItem] as a column of radio rows, which wrap their text,
 * used instead of the segmented buttons at large font scales. A [glyph] sits between the radio
 * button and the text.
 */
@Composable
private fun <T> StackedChoice(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    glyph: (@Composable (T) -> Unit)?,
) {
    Column(Modifier.fillMaxWidth().selectableGroup().padding(top = 8.dp)) {
        options.forEach { option ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) }),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(selected = option == selected, onClick = null)
                if (glyph != null) Box(Modifier.padding(start = 12.dp)) { glyph(option) }
                Text(label(option), modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp))
            }
        }
    }
}

/**
 * A row with a [Slider] for a whole number in [valueRange], moving in multiples of [step]. The new
 * value is reported when the finger lifts, not on every move, so it is cheap to store.
 *
 * @param title main text of the row; also what a screen reader calls the slider.
 * @param value the saved value.
 * @param valueRange the smallest and largest value.
 * @param step distance between the values the slider can take.
 * @param valueLabel the value as text, shown beside the title and announced as the slider's state.
 * @param onValueChangeFinished called with the chosen value once the user lets go.
 */
@Composable
fun SliderSettingItem(
    title: String,
    value: Int,
    valueRange: IntRange,
    step: Int,
    valueLabel: @Composable (Int) -> String,
    onValueChangeFinished: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Starts over from the saved value whenever it changes; the label follows the thumb meanwhile.
    val state = remember(value, valueRange, step) {
        SliderState(
            value = value.toFloat(),
            steps = (valueRange.last - valueRange.first) / step - 1,
            trackRange = valueRange.first.toFloat()..valueRange.last.toFloat(),
        )
    }
    val shown = valueLabel(state.value.roundToInt())
    SettingsItem(
        title = title,
        modifier = modifier,
        trailing = { Text(shown, style = MaterialTheme.typography.labelLarge) },
        belowContent = {
            Slider(
                state = state,
                onValueChange = { state.value = it },
                onValueChangeFinished = { onValueChangeFinished(state.value.roundToInt()) },
                modifier = Modifier.semantics {
                    contentDescription = title
                    stateDescription = shown
                },
            )
        },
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

/** Centers [content] in a band below a page's header, for its loading, empty and error states. */
@Composable
fun CenteredMessage(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxWidth().padding(vertical = 32.dp), contentAlignment = Alignment.Center) { content() }
}

/** A line of secondary text for a page's empty and error states; see [CenteredMessage]. */
@Composable
fun MessageText(@StringRes text: Int, modifier: Modifier = Modifier) {
    Text(
        modifier = modifier,
        text = stringResource(text),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
