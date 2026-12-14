package dev.simplelauncher

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

/**
 * Material 3 theme, light or dark as the system is set. Uses the system's dynamic
 * (wallpaper-based) colours on Android 12+, and the Material baseline palette otherwise.
 */
@Composable
fun LauncherTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && dark -> repairDarkScheme(dynamicDarkColorScheme(context))
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> repairLightScheme(dynamicLightColorScheme(context))
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    // Material 3 Expressive: its motion (springs) and component styles everywhere.
    MaterialExpressiveTheme(colorScheme = colors, motionScheme = MotionScheme.expressive(), content = content)
}

/** As [repairDarkScheme], for the light scheme: text roles must be dark, surfaces light. */
private fun repairLightScheme(c: ColorScheme): ColorScheme {
    val base = lightColorScheme()
    fun dark(v: Color, fallback: Color) = if (v.luminance() < 0.2f) v else fallback
    fun light(v: Color, fallback: Color) = if (v.luminance() > 0.5f) v else fallback
    return c.copy(
        primary = dark(c.primary, base.primary),
        onSurface = dark(c.onSurface, base.onSurface),
        onSurfaceVariant = dark(c.onSurfaceVariant, base.onSurfaceVariant),
        onSecondaryContainer = dark(c.onSecondaryContainer, base.onSecondaryContainer),
        onPrimaryContainer = dark(c.onPrimaryContainer, base.onPrimaryContainer),
        surface = light(c.surface, base.surface),
        surfaceContainerLow = light(c.surfaceContainerLow, base.surfaceContainerLow),
        surfaceContainerHigh = light(c.surfaceContainerHigh, base.surfaceContainerHigh),
        secondaryContainer = light(c.secondaryContainer, base.secondaryContainer),
        outlineVariant = light(c.outlineVariant, base.outlineVariant),
    )
}

/**
 * Replaces dynamic colours that some manufacturers ship broken (e.g. black text roles in a
 * dark scheme) with the Material baseline, so text always stays readable.
 */
private fun repairDarkScheme(c: ColorScheme): ColorScheme {
    val base = darkColorScheme()
    fun light(v: Color, fallback: Color) = if (v.luminance() > 0.35f) v else fallback
    fun dark(v: Color, fallback: Color) = if (v.luminance() < 0.2f) v else fallback
    return c.copy(
        primary = light(c.primary, base.primary),
        onSurface = light(c.onSurface, base.onSurface),
        onSurfaceVariant = light(c.onSurfaceVariant, base.onSurfaceVariant),
        onSecondaryContainer = light(c.onSecondaryContainer, base.onSecondaryContainer),
        onPrimaryContainer = light(c.onPrimaryContainer, base.onPrimaryContainer),
        secondaryContainer = dark(c.secondaryContainer, base.secondaryContainer),
        surface = dark(c.surface, base.surface),
        surfaceContainerLow = dark(c.surfaceContainerLow, base.surfaceContainerLow),
        surfaceContainerHigh = dark(c.surfaceContainerHigh, base.surfaceContainerHigh),
    )
}

/** Colours for text drawn straight on the wallpaper. */
data class WallpaperTextColors(val isLight: Boolean, val text: Color)

/**
 * Picks a text colour with strong contrast against the wallpaper: a near-white or near-black
 * tone from the dynamic palette, so it is tinted to match. Some manufacturers ship broken
 * dynamic colours (e.g. pure black where a light tone belongs), so every candidate is checked
 * and plain neutrals are used if none is light (or dark) enough.
 */
@Composable
fun wallpaperTextColors(wallpaperIsLight: Boolean): WallpaperTextColors {
    val context = LocalContext.current
    val candidates = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (wallpaperIsLight) {
            dynamicLightColorScheme(context).run { listOf(onPrimaryContainer, onSurface) }
        } else {
            dynamicDarkColorScheme(context).run { listOf(onPrimaryContainer, onSurface) }
        }
    } else {
        emptyList()
    }
    val text = if (wallpaperIsLight) {
        candidates.firstOrNull { it.luminance() < 0.03f } ?: Color(0xFF1B1B1F)
    } else {
        candidates.firstOrNull { it.luminance() > 0.7f } ?: Color(0xFFF3F0F4)
    }
    return remember(wallpaperIsLight, text) { WallpaperTextColors(wallpaperIsLight, text) }
}
