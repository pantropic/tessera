// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.live

/**
 * How a tile arranges the faces its live sources gave it.
 *
 * @property resting the face the tile shows in place of its icon and name, or null if the icon
 *   stays in front.
 * @property cycling the faces that take turns after the front face (the resting face, if any, or
 *   the icon).
 * @property badgeCount the notification count to badge the icon with; 0 for no badge.
 */
data class FaceStack(val resting: TileFace?, val cycling: List<TileFace>, val badgeCount: Int) {

    companion object {

        /** A tile without live content: just its icon. */
        val Empty = FaceStack(resting = null, cycling = emptyList(), badgeCount = 0)

        /**
         * Arranges [faces], as the live sources gave them, into a stack.
         *
         * - A [MediaFace] overrides everything else: the tile rests on the cover alone, with no
         *   cycling and no badge. Media wins over notifications because the cover is the whole tile.
         * - Otherwise the [NotificationBadge] becomes the badge, and a first face that
         *   [TileFace.restsOnTile] (the weather's current temperature) becomes the resting face; the
         *   rest cycle.
         */
        fun of(faces: List<TileFace>): FaceStack {
            faces.firstOrNull { it is MediaFace }?.let { return FaceStack(it, emptyList(), 0) }
            val badge = faces.filterIsInstance<NotificationBadge>().firstOrNull()?.count ?: 0
            val content = faces.filter { it !is NotificationBadge }
            val resting = content.firstOrNull()?.takeIf { it.restsOnTile }
            return FaceStack(resting, if (resting != null) content.drop(1) else content, badge)
        }
    }
}
