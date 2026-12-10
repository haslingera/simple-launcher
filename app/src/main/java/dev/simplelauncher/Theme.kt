package dev.simplelauncher

import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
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
