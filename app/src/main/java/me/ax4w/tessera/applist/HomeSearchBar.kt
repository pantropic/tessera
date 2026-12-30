// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlin.math.roundToInt
import me.ax4w.tessera.R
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

/** Space above or below a search bar. */
private val BAR_MARGIN = 8.dp

/**
 * The search bar floating at the bottom of the start screen. Swiping to the app list carries it to where
 * the list's own search field is, which takes over on arrival.
 *
 * @param progress how far the pager is towards the app list, from 0 to 1.
 * @param hidden whether it has slid off the bottom, out of the tiles' way.
 * @param toBottom whether the app list's search field is at the bottom.
 * @param onClick opens app search.
 */
@Composable
fun HomeSearchBar(
    progress: () -> Float,
    hidden: Boolean,
    toBottom: Boolean,
    colors: SearchBarColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + BAR_MARGIN
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val away by animateFloatAsState(if (hidden) 1f else 0f, label = "searchBarAway")
    val shape = RoundedCornerShape(SEARCH_BAR_HEIGHT / 2)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val heightPx = constraints.maxHeight.toFloat()
        val topPx = with(density) { top.toPx() }
        val bottomPx = heightPx - with(density) { (bottomInset + BAR_MARGIN + SEARCH_BAR_HEIGHT).toPx() }
        Row(
            Modifier
                .offset {
                    val start = lerp(bottomPx, heightPx, away)
                    IntOffset(0, lerp(start, if (toBottom) bottomPx else topPx, progress()).roundToInt())
                }
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(SEARCH_BAR_HEIGHT)
                .clip(shape)
                .background(colors.container)
                .border(1.dp, Color.White.copy(alpha = EDGE_ALPHA), shape)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_applist_search), contentDescription = null, tint = colors.content)
            Spacer(Modifier.width(16.dp))
            Text(stringResource(R.string.applist_search_hint), style = MaterialTheme.typography.bodyLarge, color = colors.content)
        }
    }
}

private const val GREY_ALPHA = 0.65f
private const val TINTED_ALPHA = 0.6f
private const val EDGE_ALPHA = 0.2f
