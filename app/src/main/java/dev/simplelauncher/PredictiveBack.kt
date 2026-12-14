package dev.simplelauncher

import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** How far a predictive back swipe has gone ([progress], 0..1), from which edge, and the fade once let go. */
internal class BackProgress {
    val progress = Animatable(0f)
    val exit = Animatable(0f)
    var fromLeft by mutableStateOf(true)
    suspend fun reset() {
        progress.snapTo(0f)
        exit.snapTo(0f)
    }
}

/**
 * Android's predictive back: while swiping, the page follows the gesture; let go and it fades
 * away before [onBack] runs, cancel and it springs back. A plain back press just fades it.
 */
@Composable
internal fun predictiveBack(enabled: Boolean, onBack: () -> Unit): BackProgress {
    val state = remember { BackProgress() }
    val scope = rememberCoroutineScope()
    val currentOnBack by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { e ->
                state.fromLeft = e.swipeEdge == BackEventCompat.EDGE_LEFT
                state.progress.snapTo(e.progress)
            }
            state.exit.animateTo(1f, tween(220, easing = FastOutLinearInEasing))
            currentOnBack()
        } catch (c: CancellationException) {
            scope.launch { state.progress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
            throw c
        }
    }
    return state
}

/** Material's predictive back motion: shrink to 90%, shift 8dp with the swipe, round the corners. */
internal fun Modifier.predictiveBackTransform(state: BackProgress): Modifier = graphicsLayer {
    val p = state.progress.value
    val scale = 1f - 0.1f * p
    scaleX = scale
    scaleY = scale
    // Once let go, the page slides away off the side it was swiped towards (no see-through fade).
    translationX = (if (state.fromLeft) 1f else -1f) * (8.dp.toPx() * p + size.width * state.exit.value)
    shape = RoundedCornerShape(32.dp * p)
    clip = p > 0f
}

/**
 * Room at the top: the status bar's height even while it's hidden, and any camera cutout,
 * wherever the phone has it (top, corner or side).
 */
internal val SafeTop: WindowInsets
    @Composable get() = WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)

/** [SafeTop] plus the navigation bar: what full-screen pages keep clear of. */
internal val SafeAll: WindowInsets
    @Composable get() = SafeTop.union(WindowInsets.navigationBars)
