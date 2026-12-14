package dev.simplelauncher

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin

/** Apps that are known to pull people in; offered first on the "pause" step when installed. */
private val DISTRACTING = listOf(
    "com.instagram.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
    "com.google.android.youtube", "com.reddit.frontpage", "com.twitter.android",
    "com.facebook.katana", "com.instagram.barcelona", "com.snapchat.android",
    "com.netflix.mediaclient", "com.pinterest", "tv.twitch.android.app",
    "com.linkedin.android", "com.bereal.ft", "com.tumblr", "com.facebook.orca",
)

/** Good candidates for a favourite (music, maps, camera, reading, notes…), when installed. */
private val FAVOURITE_HINTS = listOf(
    "com.spotify.music", "com.google.android.apps.maps", "com.google.android.GoogleCamera",
    "com.sec.android.app.camera", "com.android.camera", "com.amazon.kindle",
    "com.google.android.keep", "com.google.android.apps.youtube.music",
    "com.google.android.apps.podcasts", "au.com.shiftyjelly.pocketcasts",
    "com.google.android.calendar", "com.google.android.apps.photos", "com.audible.application",
)

private const val CHIPS = 8

private enum class Step { Welcome, Home, Time, Weather, Pause, Favourite, Done }

private class Palette(val bg: Color, val fg: Color, val muted: Color, val soft: Color, val line: Color)

@Composable
private fun palette(): Palette {
    val dark = isSystemInDarkTheme()
    val bg = if (dark) Color(0xFF0E0E0E) else Color.White
    val fg = if (dark) Color.White else Color(0xFF111111)
    return Palette(bg, fg, fg.copy(alpha = 0.64f), fg.copy(alpha = 0.06f), fg.copy(alpha = 0.2f))
}

/**
 * First-run onboarding: a few calm steps that explain the idea (less screen time) and ask for
 * what the launcher needs. Every step can be skipped and changed later.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Onboarding(
    vm: LauncherViewModel,
    isHome: () -> Boolean,
    onSetHome: () -> Unit,
    onAllowLocation: () -> Unit,
) {
    val c = palette()
    val haptic = LocalHapticFeedback.current
    var stepIndex by rememberSaveable { mutableStateOf(0) }
    val step = Step.entries[stepIndex]
    val apps by vm.allApps.collectAsState()
    val times by vm.appTimes.collectAsState()
    val screenTime by vm.screenTime.collectAsState()
    val weather by vm.weather.collectAsState()
    val paused by vm.pausedApps.collectAsState()
    var favKey by remember { mutableStateOf(vm.favouriteKey()) }

    // Predictive back: the step shrinks with the swipe and the previous one shows behind it.
    var backFrom by remember { mutableStateOf<Step?>(null) }
    val back = predictiveBack(enabled = stepIndex > 0) {
        backFrom = Step.entries[stepIndex]
        stepIndex--
    }
    LaunchedEffect(stepIndex) {
        if (backFrom != null) {
            back.reset()
            backFrom = null
        }
    }

    // Distracting apps first (installed ones from the list, then the most-used), favourites
    // from the remaining most-used apps or familiar "good" ones.
    val pauseChoices = remember(apps, times) {
        val byPkg = apps.groupBy { it.component.packageName }
        val known = DISTRACTING.mapNotNull { byPkg[it]?.first() }
        val used = apps.sortedByDescending { times?.get(it.component.packageName) ?: 0L }
            .filter { (times?.get(it.component.packageName) ?: 0L) > 0L }
        (known + used).distinctBy { it.key }.take(CHIPS)
    }
    val favouriteChoices = remember(apps, times) {
        val byPkg = apps.groupBy { it.component.packageName }
        val hints = FAVOURITE_HINTS.mapNotNull { byPkg[it]?.first() }
        val used = apps.filter { it.component.packageName !in DISTRACTING }
            .sortedByDescending { times?.get(it.component.packageName) ?: 0L }
        (hints + used).distinctBy { it.key }.filter { it.component.packageName !in DISTRACTING }.take(CHIPS)
    }

    fun next() {
        if (stepIndex < Step.entries.lastIndex) {
            var i = stepIndex + 1
            // Skip what's already set up, and choices with nothing to choose from.
            while (true) {
                val s = Step.entries[i]
                val done = (s == Step.Home && isHome()) || (s == Step.Time && vm.hasUsageAccess()) ||
                    (s == Step.Weather && vm.hasLocationPermission()) ||
                    (s == Step.Pause && pauseChoices.isEmpty()) || (s == Step.Favourite && favouriteChoices.isEmpty())
                if (!done || i == Step.entries.lastIndex) break
                i++
            }
            stepIndex = i
        } else vm.finishOnboarding()
    }

    Surface(color = c.bg, contentColor = c.fg, modifier = Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(SafeAll).padding(top = 24.dp, bottom = 24.dp)) {
            StepProgress(stepIndex, Step.entries.size, c)
            @Composable
            fun Page(s: Step, modifier: Modifier = Modifier) {
                Column(modifier.fillMaxSize().background(c.bg).padding(horizontal = 32.dp)) {
                    // The picture sits centred between the dots and the title.
                    Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        when (s) {
                            Step.Welcome -> BreathingFlower(c)
                            Step.Home -> IconDisc(R.drawable.ic_home, c)
                            Step.Time -> screenTime?.let { ms ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(formatDuration(ms), fontSize = 56.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                                    Text(stringResource(R.string.ob_time_today), color = c.muted, style = MaterialTheme.typography.bodyLarge)
                                }
                            } ?: IconDisc(R.drawable.ic_hourglass, c)
                            Step.Weather -> WeatherPreview(weather, c)
                            Step.Pause -> Chips(pauseChoices, { it.component.packageName in paused }, c) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.togglePause(it)
                            }
                            Step.Favourite -> Chips(favouriteChoices, { it.key == favKey }, c) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val pick = if (favKey == it.key) null else it
                                vm.setFavourite(pick)
                                favKey = pick?.key
                            }
                            Step.Done -> SwipeHint(c)
                        }
                    }
                    Text(
                        stringResource(s.title()),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(s.body()), style = MaterialTheme.typography.bodyLarge, color = c.muted)
                    // Fixed room for the text, so titles don't jump between steps.
                    Spacer(Modifier.height(32.dp))
                }
            }
            Box(Modifier.weight(1f)) {
                // The step you'd go back to, underneath while swiping (dimmed less as you go).
                if (stepIndex > 0 && backFrom == null && back.progress.value > 0f) {
                    Page(Step.entries[stepIndex - 1])
                    Box(
                        Modifier.fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.08f * (1f - back.progress.value))),
                    )
                }
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        if (backFrom != null) {
                            // The swiped step already shrank away over this one.
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (fadeIn(tween(320, 80)) + slideInVertically(tween(420, easing = FastOutSlowInEasing)) { it / 24 }) togetherWith
                                fadeOut(tween(160))
                        }
                    },
                    label = "onboarding",
                ) { s ->
                    val swiped = if (backFrom != null) s == backFrom else s == step
                    Page(s, if (swiped) Modifier.predictiveBackTransform(back) else Modifier)
                }
            }

            val pausedCount = pauseChoices.count { it.component.packageName in paused }
            val favName = favouriteChoices.firstOrNull { it.key == favKey }?.label
            val primary = when (step) {
                Step.Welcome -> stringResource(R.string.ob_welcome_go)
                Step.Home -> stringResource(R.string.ob_home_go)
                Step.Time -> stringResource(R.string.ob_time_go)
                Step.Weather -> stringResource(R.string.ob_weather_go)
                Step.Pause -> if (pausedCount > 0) pluralStringResource(R.plurals.ob_pause_go, pausedCount, pausedCount)
                    else stringResource(R.string.ob_continue)
                Step.Favourite -> favName?.let { stringResource(R.string.ob_fav_go, it) } ?: stringResource(R.string.ob_continue)
                Step.Done -> stringResource(R.string.ob_done_go)
            }
            val secondary = when (step) {
                Step.Welcome, Step.Done -> null
                Step.Home -> stringResource(R.string.ob_later)
                else -> stringResource(R.string.ob_not_now)
            }
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                // Material 3 Expressive buttons: medium size, with the shape morphing when pressed.
                val buttonHeight = ButtonDefaults.MediumContainerHeight
                Button(
                    onClick = {
                        when (step) {
                            Step.Home -> onSetHome()
                            Step.Time -> vm.openUsageAccessSettings()
                            Step.Weather -> onAllowLocation()
                            else -> {}
                        }
                        next()
                    },
                    shapes = ButtonDefaults.shapesFor(buttonHeight),
                    colors = ButtonDefaults.buttonColors(containerColor = c.fg, contentColor = c.bg),
                    contentPadding = ButtonDefaults.contentPaddingFor(buttonHeight),
                    modifier = Modifier.fillMaxWidth().heightIn(min = buttonHeight),
                ) { Text(primary, style = ButtonDefaults.textStyleFor(buttonHeight)) }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    shapes = ButtonDefaults.shapes(),
                    onClick = {
                        // "Not now" on a choice step undoes what was picked there.
                        when (step) {
                            Step.Pause -> pauseChoices.filter { it.component.packageName in paused }.forEach(vm::togglePause)
                            Step.Favourite -> { vm.setFavourite(null); favKey = null }
                            else -> {}
                        }
                        next()
                    },
                    enabled = secondary != null,
                    colors = ButtonDefaults.textButtonColors(contentColor = c.fg),
                    modifier = Modifier.height(48.dp).alpha(if (secondary != null) 1f else 0f),
                ) { Text(secondary.orEmpty(), style = MaterialTheme.typography.titleSmall) }
            }
        }
    }
}

private fun Step.title() = when (this) {
    Step.Welcome -> R.string.ob_welcome_title
    Step.Home -> R.string.ob_home_title
    Step.Time -> R.string.ob_time_title
    Step.Weather -> R.string.ob_weather_title
    Step.Pause -> R.string.ob_pause_title
    Step.Favourite -> R.string.ob_fav_title
    Step.Done -> R.string.ob_done_title
}

private fun Step.body() = when (this) {
    Step.Welcome -> R.string.ob_welcome_body
    Step.Home -> R.string.ob_home_body
    Step.Time -> R.string.ob_time_body
    Step.Weather -> R.string.ob_weather_body
    Step.Pause -> R.string.ob_pause_body
    Step.Favourite -> R.string.ob_fav_body
    Step.Done -> R.string.ob_done_body
}

/** Where you are in the introduction: Material's linear progress indicator, moving step by step. */
@Composable
private fun StepProgress(current: Int, count: Int, c: Palette) {
    val progress by animateFloatAsState(
        (current + 1f) / count,
        MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "progress",
    )
    LinearProgressIndicator(
        progress = { progress },
        color = c.fg,
        trackColor = c.fg.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 8.dp),
    )
}

/** The pause flower from the app icon, slowly breathing. */
@Composable
private fun BreathingFlower(c: Palette) {
    val t = rememberInfiniteTransition(label = "breathe")
    val k by t.animateFloat(0f, 1f, infiniteRepeatable(tween(3500, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "k")
    Canvas(Modifier.size(168.dp).graphicsLayer { val s = 0.62f + 0.38f * k; scaleX = s; scaleY = s; rotationZ = 40f * k }) {
        val unit = size.minDimension / 168f
        val r = 44f * 0.72f * unit
        val d = 40f * 0.72f * unit
        repeat(6) { i ->
            val a = Math.toRadians(i * 60.0 - 90.0)
            drawCircle(c.fg.copy(alpha = 0.12f), r, center + Offset((d * cos(a)).toFloat(), (d * sin(a)).toFloat()))
        }
    }
}

/** An icon on one of Material 3 Expressive's shapes (the 9-sided "cookie"). */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun IconDisc(icon: Int, c: Palette) {
    Box(Modifier.size(160.dp).background(c.soft, MaterialShapes.Cookie9Sided.toShape()), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, Modifier.size(80.dp), tint = c.fg)
    }
}

@Composable
private fun WeatherPreview(weather: Weather?, c: Palette) {
    if (weather == null) {
        IconDisc(R.drawable.ic_w_partly_day, c)
        return
    }
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = c.soft, contentColor = c.fg),
        modifier = Modifier.width(200.dp),
    ) {
    Column(
        Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${weather.temperature}${weather.unit}", fontSize = 32.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Icon(painterResource(weatherIcon(weather)), null, Modifier.size(28.dp), tint = c.fg)
        }
        Text(weatherText(weather.code, weather.isDay)?.let { stringResource(it) }.orEmpty(), color = c.muted, style = MaterialTheme.typography.bodyMedium)
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Chips(apps: List<AppEntry>, selected: (AppEntry) -> Boolean, c: Palette, onToggle: (AppEntry) -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        apps.forEach { app ->
            val on = selected(app)
            FilterChip(
                selected = on,
                onClick = { onToggle(app) },
                label = { Text(app.label, maxLines = 1) },
                leadingIcon = if (on) {
                    { Icon(painterResource(R.drawable.ic_check), null, Modifier.size(FilterChipDefaults.IconSize)) }
                } else null,
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = c.bg,
                    labelColor = c.fg,
                    selectedContainerColor = c.fg,
                    selectedLabelColor = c.bg,
                    selectedLeadingIconColor = c.bg,
                ),
                border = FilterChipDefaults.filterChipBorder(enabled = true, selected = on, borderColor = c.line),
            )
        }
    }
}

/** The search bar with a fingertip drawing the swipe up from it. */
@Composable
private fun SwipeHint(c: Palette) {
    val t = rememberInfiniteTransition(label = "swipe")
    val p by t.animateFloat(0f, 1f, infiniteRepeatable(tween(2200, easing = LinearEasing)), label = "p")
    // 0–15%: fade in; 15–70%: rise; 70–100%: rise a little more and fade out.
    val rise = when {
        p < 0.7f -> FastOutSlowInEasing.transform((p / 0.7f).coerceIn(0f, 1f)) * 72f
        else -> 72f + (p - 0.7f) / 0.3f * 16f
    }
    val fade = when { p < 0.15f -> p / 0.15f; p < 0.7f -> 1f; else -> 1f - (p - 0.7f) / 0.3f }
    Box(Modifier.width(260.dp).height(200.dp)) {
        Row(
            Modifier.align(Alignment.Center).fillMaxWidth().height(56.dp).background(c.soft, CircleShape).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(R.drawable.ic_search), null, Modifier.size(22.dp), tint = c.fg)
            Spacer(Modifier.width(14.dp))
            Text(stringResource(R.string.search_placeholder), color = c.muted, style = MaterialTheme.typography.bodyLarge)
        }
        Box(
            Modifier.align(Alignment.Center).offset(y = (-rise).dp).size(30.dp).alpha(fade)
                .background(c.fg.copy(alpha = 0.25f), CircleShape)
        )
    }
}
