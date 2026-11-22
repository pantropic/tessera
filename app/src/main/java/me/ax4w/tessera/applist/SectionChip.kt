// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

private const val DISABLED_ALPHA = 0.38f

/** Size of the glyph a [SectionChip] shows for [SectionId.Tiles]. */
private val GLYPH_SIZE = 20.dp

/**
 * Spoken name of a section: "Tessera tiles", the letter itself, or a description for
 * [OTHER_SECTION].
 */
@Composable
fun sectionName(id: SectionId): String = when (id) {
    SectionId.Tiles -> stringResource(R.string.applist_section_tiles)
    is SectionId.Letter ->
        if (id.letter == OTHER_SECTION) stringResource(R.string.applist_section_other) else id.letter.toString()
}

/**
 * A rounded-square section badge, used for sticky headers and jump grid targets. Letter sections
 * show their letter, the tiles section a tile glyph.
 *
 * @param id the section shown.
 * @param onClick called on tap; null makes the chip non-interactive.
 * @param enabled false dims the chip and ignores taps.
 * @param size edge length of the chip.
 * @param description accessibility label; defaults to the section name.
 */
@Composable
fun SectionChip(
    id: SectionId,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 40.dp,
    description: String = sectionName(id),
) {
    val clickable = if (onClick != null && enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer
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
        when (id) {
            SectionId.Tiles -> Icon(
                painter = painterResource(R.drawable.ic_applist_tiles),
                contentDescription = null,
                modifier = Modifier.size(GLYPH_SIZE),
                tint = contentColor,
            )
            is SectionId.Letter -> Text(
                text = id.letter.toString(),
                modifier = Modifier.clearAndSetSemantics {},
                style = MaterialTheme.typography.titleMedium,
                color = contentColor,
            )
        }
    }
}
