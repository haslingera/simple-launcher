package dev.simplelauncher

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable

/**
 * Room at the top: the status bar's height even while it's hidden, and any camera cutout,
 * wherever the phone has it (top, corner or side).
 */
@OptIn(ExperimentalLayoutApi::class)
internal val SafeTop: WindowInsets
    @Composable get() = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)

/** [SafeTop] plus the navigation bar: what full-screen pages keep clear of. */
internal val SafeAll: WindowInsets
    @Composable get() = SafeTop.union(WindowInsets.navigationBars)
