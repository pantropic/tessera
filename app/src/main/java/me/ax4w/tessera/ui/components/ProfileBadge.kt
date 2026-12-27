// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import me.ax4w.tessera.R
import me.ax4w.tessera.apps.LaunchKey
import me.ax4w.tessera.apps.ProfileMark
import me.ax4w.tessera.ui.appContainer

/** Diameter of the mark's disc as a fraction of the icon's side. */
private const val DISC_FRACTION = 0.4f

/** Side of the symbol as a fraction of the disc's diameter. */
private const val SYMBOL_FRACTION = 0.64f

/** Width of the gap between the disc and the icon as a fraction of the disc's diameter. */
private const val GAP_FRACTION = 0.1f

/** The mark of the profile the app or shortcut [key] belongs to; null for a personal one. */
@Composable
internal fun profileMarkOf(key: LaunchKey): ProfileMark? {
    val marks by appContainer().appRepository.profileMarks.collectAsState()
    return marks[key.userSerial]
}

/** What screen readers say for this mark. */
@get:StringRes
internal val ProfileMark.label: Int
    get() = when (this) {
        ProfileMark.Work -> R.string.app_work
        ProfileMark.Clone -> R.string.app_clone
    }

/** The symbol on this mark's disc. */
@get:DrawableRes
private val ProfileMark.symbol: Int
    get() = when (this) {
        ProfileMark.Work -> R.drawable.ic_app_work
        ProfileMark.Clone -> R.drawable.ic_app_clone
    }

/**
 * Puts [mark] on an icon: a disc in [color] with the mark's symbol, in the icon's bottom end corner.
 *
 * The symbol and a gap around the disc are cut out of the icon rather than painted, so whatever is
 * behind shows through: it fits every tile color, glass tiles and the app list without knowing the background.
 */
@Composable
internal fun Modifier.profileBadge(mark: ProfileMark, color: Color): Modifier {
    val symbol = painterResource(mark.symbol)
    return this
        // Cutting out must only reach the icon, not the tile it is on.
        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
        .drawWithContent {
            drawContent()
            val disc = size.minDimension * DISC_FRACTION
            val left = if (layoutDirection == LayoutDirection.Ltr) size.width - disc else 0f
            translate(left, size.height - disc) {
                val center = Offset(disc / 2f, disc / 2f)
                drawCircle(Color.Black, radius = disc * (0.5f + GAP_FRACTION), center = center, blendMode = BlendMode.Clear)
                drawCircle(color, radius = disc / 2f, center = center)
                val side = disc * SYMBOL_FRACTION
                val inset = (disc - side) / 2f
                val bounds = Rect(Offset(inset, inset), Size(side, side))
                drawContext.canvas.withSaveLayer(bounds, Paint().apply { blendMode = BlendMode.DstOut }) {
                    translate(inset, inset) { with(symbol) { draw(Size(side, side)) } }
                }
            }
        }
}
