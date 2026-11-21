// SPDX-License-Identifier: Apache-2.0
package me.ax4w.tessera.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

/**
 * Root theme for every Tessera screen.
 *
 * Colors always come from the wallpaper (Material You dynamic color), which is guaranteed to be
 * available because the app's minSdk is 31. There is deliberately no static fallback palette.
 *
 * @param darkTheme whether to use the dark variant; follows the system setting by default.
 * @param content the UI to theme.
 */
@Composable
fun TesseraTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)

    MaterialTheme(
        colorScheme = colorScheme,
        typography = TesseraTypography,
        content = content,
    )
}
