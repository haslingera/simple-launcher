package dev.simplelauncher

import android.text.format.DateFormat
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.exp
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Material 3 "emphasized" easing, for closing. */
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** A gentle overshoot: used for opening and for springing back, so both settle with a small bounce. */
private val Bounce = CubicBezierEasing(0.34f, 1.18f, 0.64f, 1f)

/** Default close length (back, tap outside); a swipe down uses the finger's speed instead. */
private const val CLOSE_MS = 220

/** With a single match left, it opens after this pause (so you can see what is opening). */
private const val AUTO_LAUNCH_DELAY_MS = 250L

/** Rubber band: how far the hint can be pulled at most, and how quickly it stiffens. */
private val BandMax = 40.dp
private val BandStiffness = 140.dp

/** Pull this far to arm the swipe (haptic tick, hint goes away); let go to open. */
private val ArmDistance = 130.dp

/** The clock goes ahead of the hint by this factor, and shrinks to this size once the sheet is up. */
private const val CLOCK_LEAD = 1.25f
private const val CLOCK_OPEN_SCALE = 0.9f

/** 4.5 rows visible: the top half-row fades out, showing that there is more to scroll to. */
private val RowHeight = 60.dp
private val ListHeight = RowHeight * 4.5f
private val FadeHeight = 120.dp
/** (position within the fade, alpha) */
private val FadeStops = listOf(0f to 0f, 0.125f to 0.03f, 0.25f to 0.12f, 0.375f to 0.28f, 0.5f to 0.5f,
    0.625f to 0.72f, 0.75f to 0.88f, 0.875f to 0.97f, 1f to 1f)

/** Search bar (56dp) plus its 8dp gap above and 16dp gap to the keyboard. */
private val BarBlock = 80.dp


/**
 * How long an animation over [distanceDp] takes after a release at [velocityDpPerMs]: it carries
 * on at about the finger's speed, so a flick is quick and a slow pull glides.
 */
private fun durationFor(velocityDpPerMs: Float, distanceDp: Float): Int {
    val speed = maxOf(abs(velocityDpPerMs), 0.6f)
    return (0.7f * distanceDp / speed).toInt().coerceIn(140, 380)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherScreen(
    vm: LauncherViewModel,
    resetSignal: Int,
    blurAvailable: Boolean,
    wallpaperColors: WallpaperTextColors,
    onBackdropProgress: (Float) -> Unit,
    onRequestLocation: () -> Unit,
    onExpandNotifications: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current
    val view = LocalView.current

    // 0 = home, 1 = sheet up. Driven by animations only; while dragging, only the rubber band moves.
    val progress = remember { Animatable(0f) }
    // How far the finger has pulled up (px). Shown through the rubber band, never 1:1.
    val pull = remember { Animatable(0f) }
    var armed by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var launching by remember { mutableStateOf(false) }

    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val engine by vm.engine.collectAsStateWithLifecycle()

    // The engine picker: null = hidden, "" = opened from the home screen, else a search to run
    // once an engine is picked (first web search).
    var pickerFor by remember { mutableStateOf<String?>(null) }

    val currentProgressCallback by rememberUpdatedState(onBackdropProgress)
    LaunchedEffect(Unit) {
        snapshotFlow { progress.value.coerceIn(0f, 1f) }.collect { currentProgressCallback(it) }
    }

    // Measurements for placing the clock in the middle of the space above the sheet.
    var rootHeight by remember { mutableFloatStateOf(0f) }
    var sheetContentHeight by remember { mutableFloatStateOf(0f) }
    var clockCenter by remember { mutableFloatStateOf(0f) }
    // The keyboard's height, remembered from its last appearance, so the clock can head for its
    // final spot before the keyboard has finished (or even started) sliding in.
    val imeTargetBottom = WindowInsets.imeAnimationTarget.getBottom(density)
    var keyboardHeight by remember { mutableFloatStateOf(0f) }
    if (imeTargetBottom > 0) keyboardHeight = imeTargetBottom.toFloat()
    val navBarHeight = WindowInsets.navigationBars.getBottom(density).toFloat()

    fun sheetFinalHeight(): Float {
        val content = if (sheetContentHeight > 0f) sheetContentHeight else with(density) { (ListHeight + BarBlock).toPx() }
        val bottom = maxOf(navBarHeight, if (keyboardHeight > 0f) keyboardHeight else rootHeight * 0.38f)
        return content + bottom
    }

    fun open(durationMs: Int) {
        searchOpen = true
        scope.launch { progress.animateTo(1f, tween(durationMs, easing = Bounce)) }
        scope.launch { pull.animateTo(0f, tween(durationMs, easing = Bounce)) }
    }

    fun close(durationMs: Int = CLOSE_MS, animate: Boolean = true) {
        searchOpen = false
        launching = false
        vm.setQuery("")
        // Keep the field focused while the keyboard slides out: dropping focus first made the
        // keyboard switch to a different, taller layout mid-animation (a visible jump).
        keyboard?.hide()
        scope.launch {
            if (animate) progress.animateTo(0f, tween(durationMs, easing = Emphasized)) else progress.snapTo(0f)
        }
    }

    fun searchTheWeb() {
        val text = query.trim()
        if (text.isEmpty()) return
        val chosen = engine
        if (chosen == null) {
            pickerFor = text
            return
        }
        launching = true
        if (!vm.searchWeb(chosen, text)) launching = false
    }

    fun launchApp(app: AppEntry) {
        if (launching) return
        launching = true
        // On success the search is cleared in onStop, once the app covers the launcher.
        if (!vm.launch(app)) launching = false
    }

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) {
            close(animate = false)
            pull.snapTo(0f)
            armed = false
        }
    }

    // Close the search the moment the keyboard *starts* to hide (e.g. on back), not when it is
    // gone, so the backdrop clears while the keyboard slides away. Opening needs the keyboard to
    // have appeared first, otherwise this would close the search before it is shown.
    var imeWasShown by remember { mutableStateOf(false) }
    LaunchedEffect(imeTargetBottom > 0, searchOpen) {
        when {
            !searchOpen -> imeWasShown = false
            imeTargetBottom > 0 -> imeWasShown = true
            imeWasShown && !launching -> close()
        }
    }

    // Only one app left: open it.
    LaunchedEffect(results, searchOpen) {
        val only = results.singleOrNull() ?: return@LaunchedEffect
        if (!searchOpen || query.isBlank()) return@LaunchedEffect
        delay(AUTO_LAUNCH_DELAY_MS)
        launchApp(only)
    }

    // Back without a keyboard on screen (with one, the keyboard hides first; see above).
    BackHandler(enabled = searchOpen) { close() }
    BackHandler(enabled = !searchOpen) { /* Home has nowhere to go back to. */ }

    // No container behind the results: the dimmed wallpaper is their background, so it dims
    // enough for the light text to read, more on a light wallpaper.
    val maxDim = (if (wallpaperColors.isLight) 0.6f else 0.4f) + if (blurAvailable) 0f else 0.15f
    val scrim = MaterialTheme.colorScheme.scrim

    val bandMaxPx = with(density) { BandMax.toPx() }
    val bandStiffnessPx = with(density) { BandStiffness.toPx() }
    fun band(pullPx: Float) = bandMaxPx * (1f - exp(-maxOf(pullPx, 0f) / bandStiffnessPx))


    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { rootHeight = it.height.toFloat() }
            .background(scrim.copy(alpha = progress.value.coerceIn(0f, 1f) * maxDim))
            // Long-press the home screen for the (only) setting: the web search engine.
            .pointerInput(searchOpen) {
                if (searchOpen) return@pointerInput
                detectTapGestures(onLongPress = {
                    view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                    pickerFor = ""
                })
            }
            .pointerInput(searchOpen) {
                if (searchOpen) return@pointerInput
                val armAt = ArmDistance.toPx()
                val pullDown = 48.dp.toPx()
                val velocity = VelocityTracker()
                var total = 0f
                var shadeOpened = false
                fun tick(value: Boolean) {
                    val feedback = when {
                        Build.VERSION.SDK_INT >= 34 && value -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                        Build.VERSION.SDK_INT >= 34 -> HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
                        value -> HapticFeedbackConstants.CONTEXT_CLICK
                        else -> HapticFeedbackConstants.CLOCK_TICK
                    }
                    view.performHapticFeedback(feedback)
                }
                fun setArmed(value: Boolean) {
                    if (value == armed) return
                    armed = value
                    tick(value)
                }
                detectVerticalDragGestures(
                    onDragStart = {
                        velocity.resetTracking()
                        total = 0f
                        shadeOpened = false
                    },
                    onDragEnd = {
                        // Upward speed in dp per millisecond.
                        val v = -velocity.calculateVelocity().y / density.density / 1000f
                        val opens = armed || (v > 1.2f && total > 30.dp.toPx())
                        if (opens) {
                            // A quick flick opens without reaching the threshold: tick now instead.
                            if (!armed) tick(true)
                            open(durationFor(v, sheetFinalHeight() / density.density))
                        } else {
                            val ms = durationFor(v, 60f) + 140
                            scope.launch { pull.animateTo(0f, tween(ms, easing = Bounce)) }
                        }
                        armed = false
                    },
                    onDragCancel = {
                        armed = false
                        scope.launch { pull.animateTo(0f, tween(300, easing = Bounce)) }
                    },
                ) { change, dy ->
                    velocity.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    total -= dy
                    if (total < 0f) {
                        // Pulling down on the home screen opens the notification shade.
                        if (-total > pullDown && !shadeOpened) {
                            shadeOpened = true
                            onExpandNotifications()
                        }
                    } else {
                        scope.launch { pull.snapTo(total) }
                        setArmed(total > armAt)
                    }
                }
            },
    ) {
        HomeContent(
            weather = weather,
            hasLocationPermission = vm.hasLocationPermission(),
            onRequestLocation = onRequestLocation,
            textColor = wallpaperColors.text,
            // Measured before the layer, so the shift doesn't feed back into the measurement.
            clockModifier = Modifier
                .onGloballyPositioned { clockCenter = it.positionInRoot().y + it.size.height / 2f }
                .graphicsLayer {
                    val p = progress.value
                    val target = (rootHeight - sheetFinalHeight()) / 2f
                    translationY = -band(pull.value) * CLOCK_LEAD + p * (target - clockCenter)
                    val scale = 1f - p * (1f - CLOCK_OPEN_SCALE)
                    scaleX = scale
                    scaleY = scale
                },
        )

        // Always there: the search bar sits at the bottom of the home screen and rides up with
        // the keyboard. Tapping it, or swiping up, opens the search.
        val imeShowing = WindowInsets.ime.getBottom(density) > 0
        run {
            SearchContent(
                open = searchOpen,
                imeShowing = imeShowing,
                listAlpha = { progress.value.coerceIn(0f, 1f) },
                onFieldFocused = { if (!searchOpen) open(CLOSE_MS) },
                sheetModifier = Modifier.graphicsLayer {
                    // The rubber band holds the bar back while pulling up.
                    translationY = -band(pull.value)
                },
                onContentHeight = { sheetContentHeight = it.toFloat() },
                query = query,
                results = results,
                cachedIcon = vm::cachedIcon,
                loadIcon = vm::icon,
                onQueryChange = vm::setQuery,
                onLaunch = ::launchApp,
                onAppInfo = vm::openAppInfo,
                engine = engine,
                onSearchWeb = ::searchTheWeb,
                onDismiss = { velocityDpPerMs ->
                    if (velocityDpPerMs == null) close()
                    else close(durationFor(velocityDpPerMs, sheetFinalHeight() / density.density))
                },
            )
        }
    }

    pickerFor?.let { pending ->
        SearchEnginePicker(
            title = stringResource(if (pending.isEmpty()) R.string.engine_title else R.string.engine_first_title),
            current = engine,
            onPick = { picked ->
                vm.setEngine(picked)
                pickerFor = null
                if (pending.isNotEmpty()) {
                    launching = true
                    if (!vm.searchWeb(picked, pending)) launching = false
                }
            },
            onDismiss = { pickerFor = null },
        )
    }
}

@Composable
private fun HomeContent(
    weather: Weather?,
    hasLocationPermission: Boolean,
    onRequestLocation: () -> Unit,
    textColor: Color,
    clockModifier: Modifier,
) {
    val context = LocalContext.current
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val locale = Locale.getDefault()
    val dateText = now.format(
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEdMMM"), locale)
    )
    val infoLine = listOfNotNull(
        dateText,
        weather?.let { "${it.temperature}${it.unit}" },
        weather?.description?.ifEmpty { null }?.replaceFirstChar { it.titlecase(locale) },
    ).joinToString("  ·  ")

    val type = MaterialTheme.typography
    val onWallpaper = textColor

    Column(
        Modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Column(clockModifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            infoLine,
            style = type.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = onWallpaper,
            textAlign = TextAlign.Center,
        )
        if (weather == null && !hasLocationPermission) {
            Text(
                "Tap to show weather",
                style = type.labelLarge,
                color = onWallpaper.copy(alpha = 0.85f),
                modifier = Modifier
                    .padding(top = 4.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onRequestLocation,
                    ),
            )
        }
        }
        // Centred in the space above the search bar.
        Spacer(Modifier.weight(1f))
        Spacer(Modifier.height(BarBlock))
    }
}

@Composable
private fun SearchContent(
    open: Boolean,
    imeShowing: Boolean,
    listAlpha: () -> Float,
    onFieldFocused: () -> Unit,
    sheetModifier: Modifier,
    onContentHeight: (Int) -> Unit,
    query: String,
    results: List<AppEntry>,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    onQueryChange: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    engine: SearchEngine?,
    onSearchWeb: () -> Unit,
    /** Called with the swipe's downward speed in dp/ms, or null for a tap or key. */
    onDismiss: (Float?) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    LaunchedEffect(open) {
        if (open) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    // Let go of the field only once the keyboard is fully gone (dropping it earlier made the
    // keyboard jump), so the next tap on the bar opens the search again.
    LaunchedEffect(open, imeShowing) {
        if (!open && !imeShowing) focusManager.clearFocus()
    }
    val density = LocalDensity.current
    val dismissDistance = with(density) { 56.dp.toPx() }
    val colors = MaterialTheme.colorScheme

    Box(
        Modifier
            .fillMaxSize()
            // Swipe down anywhere closes the search, at the swipe's speed. Taps still reach the results.
            .pointerInput(open) {
                if (!open) return@pointerInput
                var dragged = 0f
                val velocity = VelocityTracker()
                detectVerticalDragGestures(onDragStart = {
                    dragged = 0f
                    velocity.resetTracking()
                }) { change, dy ->
                    velocity.addPosition(change.uptimeMillis, change.position)
                    dragged += dy
                    if (dragged > dismissDistance) {
                        change.consume()
                        dragged = Float.NEGATIVE_INFINITY
                        onDismiss(velocity.calculateVelocity().y / density.density / 1000f)
                    }
                }
            },
    ) {
        // Tapping anywhere above the sheet dismisses the search.
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = open,
                    onClick = { onDismiss(null) },
                ),
        )

        // No container: the results and search bar slide up together over the dimmed wallpaper.
        // Fixed height (4.5 rows), so nothing above moves while you type; it reaches behind the
        // keyboard, so it rides up with it.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(sheetModifier),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(ListHeight + BarBlock)
                    .onSizeChanged { onContentHeight(it.height) },
            ) {
                // Best match at the bottom, right above the search bar. The list runs down behind
                // the bar (it stops at the bar's bottom edge), so rows scroll away under it, and
                // its top half-row fades out.
                LazyColumn(
                    reverseLayout = true,
                    userScrollEnabled = open,
                    // Top padding: scrolled to the end, the last row rests below the fade, fully visible.
                    contentPadding = PaddingValues(top = FadeHeight, bottom = BarBlock - 16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(ListHeight + BarBlock - 16.dp)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = listAlpha()
                        }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                // Eased (smoothstep-like) ramp, so the top rows dissolve rather
                                // than being cut off.
                                brush = Brush.verticalGradient(
                                    *FadeStops.map { (at, a) ->
                                        (at * FadeHeight.toPx() / size.height) to Color.Black.copy(alpha = a)
                                    }.toTypedArray(),
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                            // Nothing may show around the bar's rounded ends: cut out the pill
                            // itself and everything below its middle line.
                            val barH = 56.dp.toPx() // the M3 search bar input height
                            val inset = 12.dp.toPx()
                            drawRect(
                                color = Color.Black,
                                topLeft = Offset(0f, size.height - barH / 2f),
                                size = Size(size.width, barH / 2f),
                                blendMode = BlendMode.Clear,
                            )
                            drawRoundRect(
                                color = Color.Black,
                                topLeft = Offset(inset, size.height - barH),
                                size = Size(size.width - 2 * inset, barH),
                                cornerRadius = CornerRadius(barH / 2f),
                                blendMode = BlendMode.Clear,
                            )
                        },
                ) {
                    itemsIndexed(results, key = { _, app -> app.key }) { index, app ->
                        AppRow(
                            app = app,
                            isDefault = index == 0,
                            cachedIcon = cachedIcon,
                            loadIcon = loadIcon,
                            onClick = { onLaunch(app) },
                            onLongClick = { onAppInfo(app) },
                        )
                    }
                    // Last item, so it sits above the apps: search the web for what was typed.
                    // It is the highlighted (Enter) row only when no app matches.
                    if (query.isNotBlank()) {
                        item(key = "web") {
                            WebSearchRow(
                                query = query.trim(),
                                engine = engine,
                                isDefault = results.isEmpty(),
                                onClick = onSearchWeb,
                            )
                        }
                    }
                }
                SearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    onGo = {
                        val top = results.firstOrNull()
                        if (top != null) onLaunch(top) else if (query.isNotBlank()) onSearchWeb()
                    },
                    focusRequester = focus,
                    onFocused = onFieldFocused,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = 12.dp, end = 12.dp, bottom = 16.dp),
                )
            }
            // The larger of navigation bar and keyboard, never both (stacking them overshot).
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars.union(WindowInsets.ime)))
        }
    }
}

/**
 * One result row, as wide as the search bar below it. The icon has the same 8dp gap on its
 * left, top and bottom, which puts it right under the search icon. The top match
 * ([isDefault]) sits on a tonal pill: Enter opens it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AppRow(
    app: AppEntry,
    isDefault: Boolean,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val iconPx = with(LocalDensity.current) { IconSize.roundToPx() }
    val icon by produceState(cachedIcon(app), app.key) {
        if (value == null) value = loadIcon(app, iconPx)
    }
    Row(
        Modifier
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .fillMaxWidth()
            .height(IconSize + IconInset * 2)
            .clip(CircleShape)
            .background(if (isDefault) colors.secondaryContainer else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = IconInset, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(IconSize)) {
            icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(IconSize)) }
        }
        Spacer(Modifier.width(16.dp))
        Text(
            app.label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isDefault) colors.onSecondaryContainer else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Search <engine> for "…"": opens the browser on the chosen engine (asks which, the first time). */
@Composable
private fun WebSearchRow(query: String, engine: SearchEngine?, isDefault: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val label = stringResource(
        R.string.search_web,
        engine?.label ?: stringResource(R.string.the_web),
        query,
    )
    Row(
        Modifier
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .fillMaxWidth()
            .height(IconSize + IconInset * 2)
            .clip(CircleShape)
            .background(if (isDefault) colors.secondaryContainer else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = IconInset, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(IconSize)
                .background(colors.surfaceContainerHigh, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(painterResource(R.drawable.ic_web), contentDescription = null, tint = colors.onSurface)
        }
        Spacer(Modifier.width(16.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isDefault) colors.onSecondaryContainer else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Material 3 dialog for choosing the web search engine. */
@Composable
private fun SearchEnginePicker(
    title: String,
    current: SearchEngine?,
    onPick: (SearchEngine) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                SearchEngine.entries.forEach { engine ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable { onPick(engine) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = engine == current, onClick = { onPick(engine) })
                        Spacer(Modifier.width(8.dp))
                        Text(engine.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/** The Material 3 search bar (collapsed), with its standard leading search icon. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onGo: () -> Unit,
    focusRequester: FocusRequester,
    onFocused: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SearchBar(
        inputField = {
            SearchBarDefaults.InputField(
                query = query,
                onQueryChange = onQueryChange,
                onSearch = { onGo() },
                expanded = false,
                onExpandedChange = {},
                placeholder = { Text(stringResource(R.string.search_placeholder)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                        }
                    }
                } else {
                    null
                },
                modifier = Modifier
                    .focusRequester(focusRequester)
                    .onFocusChanged { if (it.isFocused) onFocused() },
            )
        },
        expanded = false,
        onExpandedChange = {},
        windowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier.fillMaxWidth(),
    ) {}
}

private val IconSize = 40.dp
private val IconInset = 8.dp
