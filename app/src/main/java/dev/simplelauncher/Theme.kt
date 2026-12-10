package dev.simplelauncher

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/**
 * Material 3 theme. Uses the system's dynamic (wallpaper-based) colours on Android 12+,
 * and the Material baseline palette otherwise. Always dark: the launcher sits on a
 * dimmed wallpaper, so light text is what stays readable.
 */
@Composable
fun LauncherTheme(content: @Composable () -> Unit) {
    val colors = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        darkColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** Colours for text drawn straight on the wallpaper. */
data class WallpaperTextColors(val isLight: Boolean, val text: Color)

/**
 * Picks a text colour with strong contrast against the wallpaper: a near-black or near-white
 * tone from the dynamic palette (so it is tinted to match), or plain neutrals before Android 12.
 */
@Composable
fun wallpaperTextColors(wallpaperIsLight: Boolean): WallpaperTextColors {
    val context = LocalContext.current
    val text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (wallpaperIsLight) dynamicLightColorScheme(context).onPrimaryContainer // tone 10
        else dynamicDarkColorScheme(context).onPrimaryContainer // tone 90
    } else {
        if (wallpaperIsLight) Color(0xFF1B1B1F) else Color(0xFFF3F0F4)
    }
    return remember(wallpaperIsLight, text) { WallpaperTextColors(wallpaperIsLight, text) }
}
