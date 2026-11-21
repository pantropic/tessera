// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.unit.dp

/** Sizes and visual constants of the start screen, kept together so they stay consistent. */
internal object StartDimens {

    /** Space between the screen edges and the grid. */
    val OuterPadding = 16.dp

    /** Space between neighboring grid cells. */
    val Gap = 8.dp

    /** Extra space between the status bar and the first row. */
    val TopSpacing = 24.dp

    /** Space below the "All apps" button, above the navigation bar. */
    val BottomSpacing = 24.dp

    /** Space between the "All apps" button and the settings button next to it. */
    val BottomButtonSpacing = 8.dp

    /**
     * Corner radius of rounded-square medium and wide tiles, as a fraction of the tile's shorter
     * side (about 24dp on a typical phone).
     */
    const val CORNER_FRACTION = 0.2f

    /** Corner radius of rounded-square small tiles, as a fraction of their side (about 16dp). */
    const val SMALL_CORNER_FRACTION = 0.28f

    /** Corner radius of rounded-square large tiles, as a fraction of their side (about 24dp). */
    const val LARGE_CORNER_FRACTION = 0.1f

    /** Padding around a tile's label in the rounded-square layout. */
    val LabelPadding = 12.dp

    /** Space between icon and label on shaped tiles, where the label sits under the icon. */
    val LabelGap = 4.dp

    /** Inset of live faces from the tile's edge on rounded squares; small, as small tiles have little room. */
    val FacePadding = 6.dp

    /** Height (and minimum width) of the notification count badge on medium and larger tiles. */
    val BadgeHeight = 24.dp

    /** Height (and minimum width) of the notification count badge on small tiles. */
    val SmallBadgeHeight = 18.dp

    /** Horizontal padding inside the count badge, for counts of two or more digits. */
    val BadgePadding = 6.dp

    /** Visible diameter of the edit buttons on a selected tile's corners. */
    val ControlButtonSize = 36.dp

    /** Touch target of the edit buttons (Material minimum). */
    val ControlTouchSize = 48.dp

    /** Size of the icons inside the edit buttons. */
    val ControlIconSize = 20.dp

    /** How far a control's center sits inside the tile's corner. */
    val ControlInset = 8.dp

    /**
     * Room reserved around each tile for its edit buttons' touch targets, so they stay inside the
     * tile's layout slot (and thus hit-testable) even where they overhang the tile.
     */
    val ControlsOverflow = ControlTouchSize / 2 - ControlInset

    /** Distance from the viewport's top/bottom edge in which dragging a tile scrolls the grid. */
    val AutoScrollEdge = 72.dp

    /** Fastest auto-scroll speed, reached at the very edge, per second. */
    val AutoScrollMaxSpeed = 1200.dp

    /** App icon size as a fraction of the tile's shorter side. */
    const val ICON_FRACTION = 0.4f

    /** App icon size on small tiles, which have no label and need a bolder glyph. */
    const val SMALL_ICON_FRACTION = 0.55f

    /** Scale of a pressed tile. */
    const val PRESSED_SCALE = 0.96f

    /** Scale of the tiles that are not selected while in edit mode. */
    const val DIMMED_SCALE = 0.94f

    /** Opacity of the tiles that are not selected while in edit mode. */
    const val DIMMED_ALPHA = 0.7f

    /** Scale of a tile while it is dragged, so it reads as lifted. */
    const val DRAGGED_SCALE = 1.04f

    /** Shadow of the selected tile. */
    val SelectedElevation = 6.dp

    /** Shadow of a dragged tile. */
    val DraggedElevation = 12.dp

    /** Smallest side of a shape preview in the shape picker. */
    val ShapePreviewMinSize = 64.dp

    /** Smallest width of a (2:1) shape preview for wide tiles. */
    val WideShapePreviewMinSize = 128.dp

    /** Space between shape previews and around the preview grid. */
    val ShapePreviewSpacing = 16.dp

    /** Width of the ring around the selected shape preview. */
    val ShapeSelectionRing = 3.dp

    /** Space between the selection ring and the shape preview inside it. */
    val ShapeSelectionGap = 4.dp

    /** Corner radius of the cell behind each shape preview. */
    val ShapeCellRadius = 20.dp

    /** Space between a preview cell's edge and the selection ring. */
    val ShapeCellPadding = 6.dp

    /** Width of the outline that separates a shape preview from its cell. */
    val ShapeOutline = 1.dp

    /** Size of the check mark on the selected shape preview. */
    val ShapeCheckSize = 24.dp
}
