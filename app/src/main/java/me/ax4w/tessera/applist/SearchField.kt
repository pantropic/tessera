// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

private const val HINT_ALPHA = 0.75f

/**
 * Rounded Material 3 search field with a leading search icon and a clear button.
 *
 * @param query current text.
 * @param onQueryChange called with the new text on every edit.
 * @param onClear called when the trailing clear button is tapped.
 * @param onGo called for the keyboard "Go" action.
 * @param hint placeholder text shown while the field is empty.
 * @param stretch how much taller the bar is drawn right now, in pixels (negative squashes it), given
 *   the bar's height; read while drawing, so a stretch animates without recomposing. The text stays
 *   centered in it.
 */
@Composable
fun AppSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onGo: () -> Unit,
    modifier: Modifier = Modifier,
    hint: String = stringResource(R.string.applist_search_hint),
    stretch: (barHeightPx: Float) -> Float = { 0f },
    colors: SearchBarColors? = null,
) {
    val container = colors?.container ?: MaterialTheme.colorScheme.surfaceContainerHigh
    val content = colors?.content ?: MaterialTheme.colorScheme.onSurface
    val shape = RoundedCornerShape(28.dp)
    // The pill is drawn here rather than by the TextField, so it can stretch beyond the field's
    // bounds while the field itself (and its text) only moves down to stay centered.
    TextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val extra = stretch(size.height)
                drawOutline(shape.createOutline(Size(size.width, size.height + extra), layoutDirection, this), container)
            }
            .graphicsLayer { translationY = stretch(size.height) / 2f },
        placeholder = { Text(hint) },
        leadingIcon = { Icon(painterResource(R.drawable.ic_applist_search), contentDescription = null) },
        trailingIcon = if (query.isEmpty()) {
            null
        } else {
            {
                IconButton(onClick = onClear) {
                    Icon(
                        painterResource(R.drawable.ic_applist_close),
                        contentDescription = stringResource(R.string.applist_clear_search),
                    )
                }
            }
        },
        singleLine = true,
        shape = shape,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = Color.Transparent,
            unfocusedContainerColor = Color.Transparent,
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            focusedTextColor = content,
            unfocusedTextColor = content,
            cursorColor = content,
            focusedPlaceholderColor = content.copy(alpha = HINT_ALPHA),
            unfocusedPlaceholderColor = content.copy(alpha = HINT_ALPHA),
            focusedLeadingIconColor = content,
            unfocusedLeadingIconColor = content,
            focusedTrailingIconColor = content,
            unfocusedTrailingIconColor = content,
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
    )
}
