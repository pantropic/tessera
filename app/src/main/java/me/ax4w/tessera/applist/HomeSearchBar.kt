// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import me.ax4w.tessera.R
import me.ax4w.tessera.settings.HomeSearch
import me.ax4w.tessera.settings.SearchBarStyle
import me.ax4w.tessera.ui.components.readableOn

/** The fill of a search bar and what is drawn on it. */
data class SearchBarColors(val container: Color, val content: Color)

/** The colors of a search bar filled as [style], in [own] color or else the theme's. */
@Composable
fun searchBarColors(style: SearchBarStyle, own: Int?): SearchBarColors {
    val scheme = MaterialTheme.colorScheme
    val color = own?.let { Color(it) } ?: scheme.primaryContainer
    val onColor = own?.let { readableOn(color) } ?: scheme.onPrimaryContainer
    return when (style) {
        SearchBarStyle.Frosted -> SearchBarColors(scheme.surfaceVariant.copy(alpha = GREY_ALPHA), scheme.onSurface)
        SearchBarStyle.Tinted -> SearchBarColors(color.copy(alpha = TINTED_ALPHA), onColor)
        SearchBarStyle.Solid -> SearchBarColors(color, onColor)
    }
}

/** Height of the search field and of the bar that stands in for it. */
internal val SEARCH_BAR_HEIGHT = 56.dp

/** Space below a search bar, and beside it. */
private val BAR_MARGIN = 8.dp
private val SIDE_MARGIN = 16.dp

/**
 * The search bar or button floating at the bottom of the start screen, as [kind] says. Swiping to the app list
 * turns a button into a bar, which ends where the list's own search field is; that takes over on arrival.
 *
 * @param progress how far the pager is towards the app list, from 0 to 1; read during layout only.
 * @param hidden whether it has slid off the bottom, out of the tiles' way.
 * @param buttonSize side of the resting button; a bar keeps [SEARCH_BAR_HEIGHT].
 * @param onClick opens app search.
 */
@Composable
fun HomeSearchBar(
    kind: HomeSearch,
    progress: () -> Float,
    hidden: Boolean,
    colors: SearchBarColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonSize: Dp = SEARCH_BAR_HEIGHT,
) {
    val bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + BAR_MARGIN
    val away = animateFloatAsState(if (hidden) 1f else 0f, label = "searchBarAway")
    val shape = RoundedCornerShape(percent = 50)
    val isBar = kind == HomeSearch.Bar
    val restSize = if (isBar) SEARCH_BAR_HEIGHT else buttonSize
    val restIcon = restSize * ICON_SHARE
    Row(
        modifier
            .fillMaxSize()
            .layout { measurable, constraints ->
                val moved = progress()
                val height = lerp(restSize.roundToPx(), SEARCH_BAR_HEIGHT.roundToPx(), moved)
                val margin = SIDE_MARGIN.roundToPx()
                val full = (constraints.maxWidth - 2 * margin).coerceAtLeast(height)
                val width = if (isBar) full else lerp(restSize.roundToPx(), full, moved)
                val bar = measurable.measure(Constraints.fixed(width, height))
                layout(constraints.maxWidth, constraints.maxHeight) {
                    val rest = constraints.maxHeight - bottom.roundToPx() - height
                    val x = if (kind == HomeSearch.ButtonRight) constraints.maxWidth - margin - width else margin
                    // Left and right are the sides of the phone, whatever the reading direction.
                    bar.place(x, lerp(rest, constraints.maxHeight, away.value * (1f - moved)))
                }
            }
            .clip(shape)
            .background(colors.container)
            .border(1.dp, Color.White.copy(alpha = EDGE_ALPHA), shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(end = BAR_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(R.drawable.ic_applist_search),
            contentDescription = null,
            modifier = Modifier.layout { measurable, _ ->
                // Centered in the resting button, moving to where a bar has it as the button widens.
                val moved = if (isBar) 1f else progress()
                val side = lerp(restIcon.roundToPx(), BAR_ICON.roundToPx(), moved)
                val start = lerp(((restSize - restIcon) / 2).roundToPx(), BAR_PADDING.roundToPx(), moved)
                val icon = measurable.measure(Constraints.fixed(side, side))
                layout(start + side, side) { icon.place(start, 0) }
            },
            tint = colors.content,
        )
        Text(
            text = stringResource(R.string.applist_search_hint),
            modifier = Modifier.graphicsLayer { alpha = if (isBar) 1f else progress() }.padding(start = 16.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = colors.content,
            maxLines = 1,
            softWrap = false,
        )
    }
}

/** A bar's icon and the space beside it. */
private val BAR_ICON = 24.dp
private val BAR_PADDING = 16.dp

/** The icon's share of a button's side. */
private const val ICON_SHARE = 24f / 56f

private const val GREY_ALPHA = 0.65f
private const val TINTED_ALPHA = 0.6f
private const val EDGE_ALPHA = 0.2f
