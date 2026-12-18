// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.musiccolors

import me.ax4w.tessera.colorthemes.SeedColors

/**
 * Milliseconds the launcher must have been on screen before a change of the music's look fades in. A change
 * that arrives sooner (the user comes back from the music app, and the look caught up on the way) snaps,
 * like every other reset when coming home.
 */
const val MUSIC_LOOK_SETTLE_MS = 700L

/** How long the colors and the music wallpaper take to fade from one song's look to the next, in milliseconds. */
const val MUSIC_LOOK_FADE_MS = 600

/**
 * How Tessera looks while one song plays: the cover's main colors, for the theme.
 *
 * @property coverColors one to three main colors of the cover, the most present first ([SeedColors.fromPixels]).
 */
data class MusicLook(val coverColors: List<Int>) {

    companion object {
        /** The look of a cover made of [pixels] (ARGB; a small copy is plenty). Null for a cover without pixels. */
        fun of(pixels: IntArray): MusicLook? = SeedColors.fromPixels(pixels).ifEmpty { null }?.let(::MusicLook)
    }
}

/**
 * Whether a change of the music's look may fade in: only once the launcher has been on screen (resumed) for
 * [MUSIC_LOOK_SETTLE_MS], so coming home snaps to the new look (see [MUSIC_LOOK_SETTLE_MS]).
 *
 * @param resumedAtMs when the launcher was last resumed, on [nowMs]'s clock; null while it isn't resumed.
 */
fun mayFadeMusicLook(resumedAtMs: Long?, nowMs: Long): Boolean =
    resumedAtMs != null && nowMs - resumedAtMs >= MUSIC_LOOK_SETTLE_MS
