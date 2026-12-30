// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.start

import androidx.compose.ui.unit.dp

/** Grid margin in dp, shared by screen measurement and badge sizing. */
private const val OUTER_PADDING_DP = 16f

/** Width of a side button's touch target in dp. */
private const val SIDE_BUTTON_SIZE_DP = 48f

/** Width the start buttons take from the grid while they sit beside it. */
internal const val SIDE_BUTTON_SPACE_DP = SIDE_BUTTON_SIZE_DP + OUTER_PADDING_DP

/** Sizes and visual constants of the start screen, kept together so they stay consistent. */
internal object StartDimens {

    /** Space between the screen edges and the grid. */
    val OuterPadding = OUTER_PADDING_DP.dp

    /** Width of the start buttons beside the tiles, including their touch targets. */
    val SIDE_BUTTON_SIZE = SIDE_BUTTON_SIZE_DP.dp

    /** Extra space between the status bar and the first row. */
    val TopSpacing = 24.dp

    /** Space below the start screen content, above the navigation bar. */
    val BottomSpacing = 24.dp

    /** Space between adjacent start buttons in either layout. */
    val ButtonSpacing = 8.dp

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

    /** Side of a shortcut button on a large tile ([TileShortcutRow]); a full touch target. */
    val ShortcutButtonSize = 48.dp

    /** Side of the (themed) icon inside a shortcut button. */
    val ShortcutIconSize = 28.dp

    /** Side of a media button on a medium tile. */
    val MediaButtonSmall = 40.dp

    /** Side of a full-color icon inside a shortcut button; it brings its own round background. */
    val ShortcutColorIconSize = 44.dp

    /** Space between shortcut buttons, and between them and the face above. */
    val ShortcutGap = 6.dp

    /** Height a large tile's face leaves free at its bottom for the shortcut buttons. */
    val ShortcutReserve = ShortcutButtonSize + ShortcutGap

    /** How far a shortcut button's color moves from the tile's color towards its content color. */
    const val SHORTCUT_BUTTON_TONE = 0.16f

    /** Inset of live faces from the tile's edge on rounded squares; small, as small tiles have little room. */
    val FacePadding = 6.dp

    /** Height (and minimum width) of the notification count badge on medium and larger tiles. */
    val BadgeHeight = 24.dp

    /** Height (and minimum width) of the notification count badge on small tiles. */
    val SmallBadgeHeight = 18.dp

    /** Space between the count badge and the tile's name, when both are at the bottom. */
    val BadgeLabelGap = 4.dp

    /** Horizontal padding inside the count badge, for counts of two or more digits. */
    val BadgePadding = 6.dp

    /**
     * How far the count badge's center sits inside the tile's outline, along its corner's diagonal. A
     * little inside, so about a third of the badge pokes out.
     */
    val BadgeInset = 3.dp

    /**
     * Room around each tile inside its layout slot, where the count badge can overhang the tile. Also how far
     * past the tile's edge a badge may reach.
     */
    val SlotOverflow = 16.dp

    /** Least distance of the edit toolbar from the screen's sides and bars. */
    val ToolbarMargin = 16.dp

    /** Space around the edit toolbar's buttons. */
    val ToolbarPadding = 8.dp

    /** Space between the edit toolbar and its tile, which keeps the resize handles free. */
    val ToolbarGap = 24.dp

    /** Height of the strip above an open folder's apps that holds its name. */
    val PanelHeaderHeight = 48.dp

    /** Distance of the panel card from the screen's side edges; less than [OuterPadding], so it wraps the apps. */
    val PanelCardInset = 6.dp

    /**
     * Space below an open folder's apps, equal to the card's margin beside them ([OuterPadding] minus
     * [PanelCardInset]), so the apps sit evenly inside the card.
     */
    val PanelBottomPadding = OuterPadding - PanelCardInset

    /** Corner radius of an open folder's panel. */
    val PanelCornerRadius = 28.dp

    /** Extra start padding of the folder name, so it lines up with the apps' labels rather than the tile edge. */
    val PanelNamePadding = 12.dp

    /** Room kept below an opened panel when scrolling it into view. */
    val PanelRevealMargin = 16.dp

    /** Distance from the viewport's top/bottom edge in which dragging a tile scrolls the grid. */
    val AutoScrollEdge = 72.dp

    /** Fastest auto-scroll speed, reached at the very edge, per second. */
    val AutoScrollMaxSpeed = 1200.dp

    /** App icon size as a fraction of the tile's shorter side. */
    const val ICON_FRACTION = 0.4f

    /** App icon size on small tiles, which have no label and need a bolder glyph. */
    const val SMALL_ICON_FRACTION = 0.55f

    /** Side of a folder tile's mini icon grid as a fraction of the tile's shorter side (icons are small, so it is bolder). */
    const val FOLDER_ICON_FRACTION = 0.6f

    /**
     * Opacity of a glass tile's color (the "Glass tiles" setting). Tile text keeps its full color, so
     * its contrast depends on how much wallpaper comes through: at 0.8 even a near-white wallpaper
     * under a dark-theme tile leaves about 4.5:1 (0.6 left under 3:1), while the wallpaper still
     * tints the tile.
     */
    const val GLASS_TILE_ALPHA = 0.8f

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
