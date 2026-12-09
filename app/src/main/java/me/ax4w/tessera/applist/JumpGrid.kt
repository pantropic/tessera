// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.applist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.R

private const val GRID_COLUMNS = 4
private const val ENTER_SCALE = 0.9f
private const val SCRIM_ALPHA = 0.32f

/**
 * Full-screen overlay with a grid of section chips (Tessera's tiles, #, A–Z), for jumping to a
 * section.
 *
 * The scrim fades while the grid card fades and scales, following Material's standard
 * container motion. Sections without entries are dimmed and not tappable.
 *
 * @param visible whether the overlay is showing.
 * @param availableSections sections that have entries.
 * @param onSection called with the chosen section; the caller scrolls and closes the overlay.
 * @param onDismiss called when the scrim is tapped.
 */
@Composable
fun JumpGrid(
    visible: Boolean,
    availableSections: Set<SectionId>,
    onSection: (SectionId) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = SCRIM_ALPHA))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClickLabel = stringResource(R.string.applist_close_options),
                        role = Role.Button,
                        onClick = onDismiss,
                    ),
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.Center),
            enter = fadeIn() + scaleIn(initialScale = ENTER_SCALE),
            exit = fadeOut() + scaleOut(targetScale = ENTER_SCALE),
        ) {
            Surface(
                modifier = Modifier.safeDrawingPadding().padding(24.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SECTION_IDS.chunked(GRID_COLUMNS).forEach { rowSections ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            rowSections.forEach { id ->
                                JumpChip(id, id in availableSections, onSection)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** A single jump target with a "Jump to X" accessibility label. */
@Composable
private fun JumpChip(id: SectionId, enabled: Boolean, onSection: (SectionId) -> Unit) {
    SectionChip(
        id = id,
        onClick = { onSection(id) },
        enabled = enabled,
        size = 56.dp,
        description = stringResource(R.string.applist_jump_to, sectionName(id)),
    )
}
