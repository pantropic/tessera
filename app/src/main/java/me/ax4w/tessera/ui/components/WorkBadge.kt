// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.components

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
import me.ax4w.tessera.ui.appContainer

/** Diameter of the briefcase's disc as a fraction of the icon's side. */
private const val DISC_FRACTION = 0.4f

/** Side of the briefcase as a fraction of the disc's diameter. */
private const val BRIEFCASE_FRACTION = 0.64f

/** Width of the gap between the disc and the icon as a fraction of the disc's diameter. */
private const val GAP_FRACTION = 0.1f

/** Whether the app or shortcut [key] belongs to a work profile, so it is marked with a briefcase. */
@Composable
internal fun isWorkApp(key: LaunchKey): Boolean {
    val workProfiles by appContainer().appRepository.workProfiles.collectAsState()
    return key.userSerial in workProfiles
}

/**
 * Marks an icon as a work app's: a disc in [color] with a briefcase, in the icon's bottom end corner.
 *
 * The briefcase and a gap around the disc are cut out of the icon rather than painted, so whatever is
 * behind shows through: it fits every tile color, glass tiles and the app list without knowing the background.
 */
@Composable
internal fun Modifier.workBadge(color: Color): Modifier {
    val briefcase = painterResource(R.drawable.ic_app_work)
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
                val side = disc * BRIEFCASE_FRACTION
                val inset = (disc - side) / 2f
                val bounds = Rect(Offset(inset, inset), Size(side, side))
                drawContext.canvas.withSaveLayer(bounds, Paint().apply { blendMode = BlendMode.DstOut }) {
                    translate(inset, inset) { with(briefcase) { draw(Size(side, side)) } }
                }
            }
        }
}
