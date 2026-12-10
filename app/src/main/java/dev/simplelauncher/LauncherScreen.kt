package dev.simplelauncher

import android.text.format.DateFormat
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
private const val CLOCK_OPEN_SCALE = 0.6f

/** Result rows visible at once; more scroll. */
private const val VISIBLE_ROWS = 4
private val RowHeight = 60.dp
private val ListHeight = RowHeight * VISIBLE_ROWS

/** Extra sheet below the screen edge, so the opening bounce never shows a gap under it. */
private val SheetOverscroll = 64.dp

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
        val content = if (sheetContentHeight > 0f) sheetContentHeight else with(density) { (ListHeight + 108.dp).toPx() }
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

    // The wallpaper only dims (no blur) behind the sheet; a light one dims more so the clock,
    // which stays visible above the sheet, keeps its contrast.
    val maxDim = if (wallpaperColors.isLight) 0.5f else 0.3f
    val scrim = MaterialTheme.colorScheme.scrim

    val bandMaxPx = with(density) { BandMax.toPx() }
    val bandStiffnessPx = with(density) { BandStiffness.toPx() }
    fun band(pullPx: Float) = bandMaxPx * (1f - exp(-maxOf(pullPx, 0f) / bandStiffnessPx))

    val hintAlpha by animateFloatAsState(
        targetValue = if (armed || searchOpen) 0f else 0.85f,
        animationSpec = tween(150),
        label = "hint",
    )

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { rootHeight = it.height.toFloat() }
            .background(scrim.copy(alpha = progress.value.coerceIn(0f, 1f) * maxDim))
            .pointerInput(searchOpen) {
                if (searchOpen) return@pointerInput
                val armAt = ArmDistance.toPx()
                val pullDown = 48.dp.toPx()
                val velocity = VelocityTracker()
                var total = 0f
                var shadeOpened = false
                fun setArmed(value: Boolean) {
                    if (value == armed) return
                    armed = value
                    val feedback = when {
                        Build.VERSION.SDK_INT >= 34 && value -> HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                        Build.VERSION.SDK_INT >= 34 -> HapticFeedbackConstants.GESTURE_THRESHOLD_DEACTIVATE
                        value -> HapticFeedbackConstants.CONTEXT_CLICK
                        else -> HapticFeedbackConstants.CLOCK_TICK
                    }
                    view.performHapticFeedback(feedback)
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
            hintModifier = Modifier.graphicsLayer {
                translationY = -band(pull.value)
                alpha = hintAlpha
            },
        )

        // Stays composed until the keyboard is fully gone, so the text field never disconnects
        // from it while it is still animating.
        val imeShowing = WindowInsets.ime.getBottom(density) > 0
        if (searchOpen || imeShowing || progress.value > 0f) {
            SearchContent(
                open = searchOpen,
                sheetModifier = Modifier.graphicsLayer {
                    translationY = (1f - progress.value) * size.height + SheetOverscroll.toPx()
                },
                onContentHeight = { sheetContentHeight = it.toFloat() },
                query = query,
                results = results,
                cachedIcon = vm::cachedIcon,
                loadIcon = vm::icon,
                onQueryChange = vm::setQuery,
                onLaunch = ::launchApp,
                onAppInfo = vm::openAppInfo,
                onDismiss = { velocityDpPerMs ->
                    if (velocityDpPerMs == null) close()
                    else close(durationFor(velocityDpPerMs, sheetFinalHeight() / density.density))
                },
            )
        }
    }
}

@Composable
private fun HomeContent(
    weather: Weather?,
    hasLocationPermission: Boolean,
    onRequestLocation: () -> Unit,
    textColor: Color,
    clockModifier: Modifier,
    hintModifier: Modifier,
) {
    val context = LocalContext.current
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val locale = Locale.getDefault()
    val timeText = now.format(
        DateTimeFormatter.ofPattern(if (DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm", locale)
    )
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
            timeText,
            style = type.displayLarge.copy(fontWeight = FontWeight.Black),
            color = onWallpaper,
        )
        Text(
            infoLine,
            style = type.titleMedium,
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
        Spacer(Modifier.height(40.dp))
        Text(
            stringResource(R.string.swipe_hint),
            style = type.labelLarge,
            color = onWallpaper.copy(alpha = 0.85f),
            modifier = hintModifier,
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun SearchContent(
    open: Boolean,
    sheetModifier: Modifier,
    onContentHeight: (Int) -> Unit,
    query: String,
    results: List<AppEntry>,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    onQueryChange: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    /** Called with the swipe's downward speed in dp/ms, or null for a tap or key. */
    onDismiss: (Float?) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(open) {
        if (open) {
            focus.requestFocus()
            keyboard?.show()
        }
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

        // A Material 3 bottom sheet of fixed height (room for 4 results), so nothing above it moves
        // while you type. It reaches behind the keyboard, so it rides up with it.
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = colors.surfaceContainerLow,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(sheetModifier),
        ) {
            Column {
                Column(Modifier.onSizeChanged { onContentHeight(it.height) }) {
                    // Drag handle: also hints that swiping down closes it.
                    Box(
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(top = 16.dp, bottom = 8.dp)
                            .size(width = 32.dp, height = 4.dp)
                            .background(colors.onSurfaceVariant.copy(alpha = 0.4f), CircleShape),
                    )
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(ListHeight)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val message = when {
                            query.isBlank() -> stringResource(R.string.type_prompt)
                            results.isEmpty() -> stringResource(R.string.no_match)
                            else -> null
                        }
                        if (message != null) {
                            Text(
                                message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                        // Best match at the bottom, right above the search bar; more than 4 scroll.
                        LazyColumn(Modifier.fillMaxSize(), reverseLayout = true) {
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
                        }
                    }
                    SearchField(
                        query = query,
                        onQueryChange = onQueryChange,
                        onGo = { results.firstOrNull()?.let(onLaunch) },
                        focusRequester = focus,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
                    )
                }
                // The larger of navigation bar and keyboard, never both (stacking them overshot).
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars.union(WindowInsets.ime)))
                Spacer(Modifier.height(SheetOverscroll))
            }
        }
    }
}

/**
 * One result, as a Material 3 one-line list item with the app icon leading, lined up under
 * the search bar's icon. The top match ([isDefault]) sits on a tonal pill: Enter opens it.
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
    ListItem(
        headlineContent = {
            Text(app.label, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingContent = {
            Box(Modifier.size(IconSize)) {
                icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(IconSize)) }
            }
        },
        colors = ListItemDefaults.colors(
            containerColor = if (isDefault) colors.secondaryContainer else Color.Transparent,
            headlineColor = if (isDefault) colors.onSecondaryContainer else colors.onSurface,
        ),
        modifier = Modifier
            .padding(vertical = 2.dp)
            .clip(CircleShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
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
                modifier = Modifier.focusRequester(focusRequester),
            )
        },
        expanded = false,
        onExpandedChange = {},
        windowInsets = WindowInsets(0, 0, 0, 0),
        modifier = modifier.fillMaxWidth(),
    ) {}
}

private val IconSize = 40.dp
