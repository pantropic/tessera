// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/*
 * Building blocks of the text faces (weather, clock): text and glyphs sized from the room the face has,
 * not from the font scale, so a face fills its tile the same way at every font size.
 */

/** Line height of face text as a multiple of its font size: tight, so stacked lines stay together. */
internal const val LINE_HEIGHT_FACTOR = 1.15f

/**
 * Sizes derived from the room a face has, so the same face fits every tile size and shape.
 *
 * @property unit the face's reference length, normally the shorter side of its area.
 */
internal class Proportions(private val unit: Dp, private val density: Density) {

    /** [fraction] of the reference length. */
    fun length(fraction: Float): Dp = unit * fraction

    /** A font size of [fraction] of the reference length, but at least [min]. */
    fun text(fraction: Float, min: Dp = 0.dp): TextUnit =
        with(density) { (unit * fraction).coerceAtLeast(min).toSp() }
}

/** A glyph in the content color. */
@Composable
internal fun FaceIcon(@DrawableRes icon: Int, size: Dp) {
    Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(size))
}

/**
 * One line of face text in the content color; its line height hugs the font size so stacks stay tight.
 *
 * @param shrinkToFit whether the text gets smaller, down to [MIN_FIT_TEXT], where [size] would not fit
 *   its width (the time on a narrow shape), instead of being cut off.
 */
@Composable
internal fun FaceText(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    weight: FontWeight? = null,
    maxLines: Int = 1,
    shrinkToFit: Boolean = false,
) {
    Text(
        text = text,
        modifier = modifier,
        style = MaterialTheme.typography.bodyMedium,
        fontSize = size,
        lineHeight = size * LINE_HEIGHT_FACTOR,
        fontWeight = weight,
        textAlign = TextAlign.Center,
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        autoSize = if (shrinkToFit) TextAutoSize.StepBased(minFontSize = MIN_FIT_TEXT, maxFontSize = size) else null,
    )
}

/** Smallest size [FaceText] shrinks to. */
private val MIN_FIT_TEXT = 8.sp
