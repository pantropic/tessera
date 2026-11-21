// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

private const val DISABLED_ALPHA = 0.38f

/** Spoken name of a section: the letter itself, or a description for [OTHER_SECTION]. */
@Composable
fun sectionName(letter: Char): String =
    if (letter == OTHER_SECTION) stringResource(R.string.applist_section_other) else letter.toString()

/**
 * A rounded-square letter badge, used for sticky headers and jump grid targets.
 *
 * @param letter the section letter shown.
 * @param onClick called on tap; null makes the chip non-interactive.
 * @param enabled false dims the chip and ignores taps.
 * @param size edge length of the chip.
 * @param description accessibility label; defaults to the section name.
 */
@Composable
fun LetterChip(
    letter: Char,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    description: String = sectionName(letter),
) {
    val clickable = if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier
    Box(
        modifier = modifier
            .size(size)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .then(clickable)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = letter.toString(),
            modifier = Modifier.clearAndSetSemantics {},
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}
