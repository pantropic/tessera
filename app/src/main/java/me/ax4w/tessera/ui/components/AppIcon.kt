// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.ax4w.tessera.apps.AppIcons
import me.ax4w.tessera.apps.AppKey
import me.ax4w.tessera.apps.IconSubject
import me.ax4w.tessera.apps.LaunchKey
import me.ax4w.tessera.apps.ProfileMark
import me.ax4w.tessera.apps.ShortcutKey
import me.ax4w.tessera.apps.SolidTint
import me.ax4w.tessera.iconpacks.PackIcon
import me.ax4w.tessera.tiles.FolderApp
import me.ax4w.tessera.tiles.TileKind
import me.ax4w.tessera.ui.appContainer

/**
 * The opaque color of the see-through ("glass") tile an icon sits on, or null on a solid surface.
 * Set by the tile, so every icon on it (the app's own, a folder's mini grid) draws its glyph as on a
 * solid tile instead of letting the wallpaper through its half-transparent tones (see [SolidTint]).
 */
val LocalGlassBackdrop = compositionLocalOf<Color?> { null }

/**
 * Loads the icons of an app, a pinned shortcut or an icon pack ([subject]) asynchronously, returning cached icons
 * immediately when available.
 *
 * @param size the size the icons will be drawn at; they are rendered at least that large, so the
 *   result stays sharp on dense screens.
 * @return the icons, or null while loading or if the subject can't be resolved.
 */
@Composable
fun rememberIcons(subject: IconSubject, size: Dp): AppIcons? {
    val loader = appContainer().appRepository.icons
    // A change of icon settings (theme, pack) reloads every visible icon.
    val style by loader.style.collectAsState()
    // Picking an icon for an app or shortcut reloads that one only.
    val chosenIcons by loader.chosenIcons.collectAsState()
    val chosen = loader.chosenFor(subject, chosenIcons)
    val icons by produceState(initialValue = loader.cached(subject, size.value), subject, size, style, chosen) {
        value = loader.load(subject, size.value)
    }
    return icons
}

/**
 * The icon of an app or pinned shortcut, drawn the way the user's icon settings say: a glyph tinted with [tint] or the
 * full-color icon, with a [ProfileMark] if it is a work or cloned app. Shows nothing (but keeps its size) while loading.
 *
 * @param key the app or shortcut.
 * @param size rendered width and height.
 * @param tint the color glyphs are drawn in; full-color icons ignore it.
 */
@Composable
fun AppIcon(
    key: LaunchKey,
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    glyph: Boolean = false,
) {
    val subject = if (glyph && key is AppKey) IconSubject.App(key, glyph = true) else IconSubject.of(key)
    IconImage(subject, size, tint, modifier.size(size), mark = profileMarkOf(key))
}

/**
 * An app icon that fills the fixed size its parent gives it (a tile icon, whose size depends on
 * the tile), rendered at that size. See [AppIcon] for [tint].
 *
 * @param showMark whether a work or cloned app gets its [ProfileMark].
 */
@Composable
fun FittedAppIcon(
    key: AppKey,
    tint: Color,
    modifier: Modifier = Modifier,
    showMark: Boolean = true,
    glyph: Boolean = false,
) {
    FittedIcon(IconSubject.App(key, glyph), tint, modifier, mark = if (showMark) profileMarkOf(key) else null)
}

/**
 * Like [FittedAppIcon], for the icon of the shortcut [key]; with [followTheme] off it keeps its own
 * colors even while icons are themed. [showMark] is off where the app itself is marked already.
 */
@Composable
fun FittedShortcutIcon(
    key: ShortcutKey,
    tint: Color,
    modifier: Modifier = Modifier,
    followTheme: Boolean = true,
    showMark: Boolean = true,
) {
    FittedIcon(IconSubject.Shortcut(key, followTheme), tint, modifier, mark = if (showMark) profileMarkOf(key) else null)
}

/** The icon pack's [icon], drawn like an app's icon it is picked for (see [AppIcon]). */
@Composable
fun FittedPackIcon(icon: PackIcon, tint: Color, modifier: Modifier = Modifier) {
    FittedIcon(IconSubject.FromPack(icon), tint, modifier)
}

/** The [FittedAppIcon] or [FittedShortcutIcon] of the folder child [child]; [showMark] as there. */
@Composable
fun FolderAppIcon(child: FolderApp, tint: Color, modifier: Modifier = Modifier, showMark: Boolean = true) {
    when (val kind = child.kind) {
        is TileKind.App -> FittedAppIcon(kind.app, tint, modifier, showMark)
        is TileKind.Shortcut -> FittedShortcutIcon(kind.shortcut, tint, modifier, showMark = showMark)
    }
}

/** An icon of [subject] that fills the size its parent gives it, rendered at that size. */
@Composable
private fun FittedIcon(subject: IconSubject, tint: Color, modifier: Modifier = Modifier, mark: ProfileMark? = null) {
    BoxWithConstraints(modifier) {
        IconImage(subject, maxWidth, tint, Modifier.fillMaxSize(), mark)
    }
}

/**
 * Draws [subject]'s icon at [size] into [modifier]'s bounds, with filtering. A glyph is tinted with
 * [tint], solid over the [LocalGlassBackdrop] on a glass tile. A [mark] goes over it in
 * [tint] ([profileBadge]), which screen readers announce.
 */
@Composable
private fun IconImage(subject: IconSubject, size: Dp, tint: Color, modifier: Modifier = Modifier, mark: ProfileMark? = null) {
    val icons = rememberIcons(subject, size)
    val backdrop = LocalGlassBackdrop.current
    val glyphFilter = remember(tint, backdrop) {
        if (backdrop == null) {
            ColorFilter.tint(tint)
        } else {
            ColorFilter.colorMatrix(ColorMatrix(SolidTint.matrix(tint.toArgb(), backdrop.toArgb())))
        }
    }
    if (icons == null) {
        Box(modifier)
    } else {
        Image(
            bitmap = icons.image,
            contentDescription = mark?.let { stringResource(it.label) },
            modifier = if (mark != null) modifier.profileBadge(mark, tint) else modifier,
            colorFilter = if (icons.tintable) glyphFilter else null,
            filterQuality = FilterQuality.Medium,
        )
    }
}
