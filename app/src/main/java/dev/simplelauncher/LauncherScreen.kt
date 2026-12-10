package dev.simplelauncher

import android.text.format.DateFormat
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

/** Material 3 "emphasized" easing; short durations keep open/close snappy. */
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)
private const val OPEN_MS = 220
private const val CLOSE_MS = 200

/** With a single match left, it opens after this pause (so you can see what is opening). */
private const val AUTO_LAUNCH_DELAY_MS = 250L

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherScreen(
    vm: LauncherViewModel,
    resetSignal: Int,
    blurAvailable: Boolean,
    wallpaperColors: WallpaperTextColors,
    onBackdropProgress: (Float) -> Unit,
    onRequestLocation: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current

    // 0 = plain wallpaper, 1 = blurred + darkened with search open. Follows the finger while swiping up.
    val progress = remember { Animatable(0f) }
    var searchOpen by remember { mutableStateOf(false) }
    var launching by remember { mutableStateOf(false) }

    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()

    val currentProgressCallback by rememberUpdatedState(onBackdropProgress)
    LaunchedEffect(Unit) {
        snapshotFlow { progress.value }.collect { currentProgressCallback(it) }
    }

    fun open() {
        searchOpen = true
        scope.launch { progress.animateTo(1f, tween(OPEN_MS, easing = Emphasized)) }
    }

    fun close(animate: Boolean = true) {
        searchOpen = false
        launching = false
        vm.setQuery("")
        // Keep the field focused while the keyboard slides out: dropping focus first made the
        // keyboard switch to a different, taller layout mid-animation (a visible jump).
        keyboard?.hide()
        scope.launch {
            // Same length and easing as the keyboard's own slide, so both move together.
            if (animate) progress.animateTo(0f, tween(CLOSE_MS, easing = Emphasized)) else progress.snapTo(0f)
        }
    }

    fun launchApp(app: AppEntry) {
        if (launching) return
        launching = true
        // On success the search is cleared in onStop, once the app covers the launcher.
        if (!vm.launch(app)) launching = false
    }

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) close(animate = false)
    }

    // Close the search the moment the keyboard *starts* to hide (e.g. on back), not when it is
    // gone, so the backdrop clears while the keyboard slides away. Opening needs the keyboard to
    // have appeared first, otherwise this would close the search before it is shown.
    val imeTargetBottom = WindowInsets.imeAnimationTarget.getBottom(density)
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

    // Light wallpapers need a deeper scrim so the light search text keeps its contrast.
    val maxDim = (if (blurAvailable) 0.45f else 0.7f) + (if (wallpaperColors.isLight) 0.15f else 0f)
    val scrim = MaterialTheme.colorScheme.scrim

    Box(
        Modifier
            .fillMaxSize()
            .background(scrim.copy(alpha = progress.value * maxDim))
            .pointerInput(searchOpen) {
                if (searchOpen) return@pointerInput
                val distance = size.height * 0.3f
                val velocity = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { velocity.resetTracking() },
                    onDragEnd = {
                        val vy = velocity.calculateVelocity().y
                        if (progress.value > 0.35f || vy < -1200f) open() else close()
                    },
                    onDragCancel = { close() },
                ) { change, dy ->
                    velocity.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    scope.launch { progress.snapTo((progress.value - dy / distance).coerceIn(0f, 1f)) }
                }
            },
    ) {
        HomeContent(
            weather = weather,
            hasLocationPermission = vm.hasLocationPermission(),
            onRequestLocation = onRequestLocation,
            textColor = wallpaperColors.text,
            modifier = Modifier.graphicsLayer {
                alpha = (1f - progress.value * 1.6f).coerceIn(0f, 1f)
                translationY = -progress.value * with(density) { 48.dp.toPx() }
            },
        )

        // The search stays composed (fading with the backdrop) until the keyboard is fully gone,
        // so the text field never disconnects from the keyboard while it is still animating.
        val imeShowing = WindowInsets.ime.getBottom(density) > 0
        if (searchOpen || imeShowing) {
            SearchContent(
                open = searchOpen,
                modifier = Modifier.graphicsLayer { alpha = progress.value },
                query = query,
                results = results,
                cachedIcon = vm::cachedIcon,
                loadIcon = vm::icon,
                onQueryChange = vm::setQuery,
                onLaunch = ::launchApp,
                onAppInfo = vm::openAppInfo,
                onDismiss = { close() },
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
    modifier: Modifier = Modifier,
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
        modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))
        Text(
            timeText,
            style = type.displayLarge.copy(fontWeight = FontWeight.Bold),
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
        Spacer(Modifier.height(40.dp))
        Text(
            stringResource(R.string.swipe_hint),
            style = type.labelLarge,
            color = onWallpaper.copy(alpha = 0.85f),
        )
        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchContent(
    open: Boolean,
    modifier: Modifier,
    query: String,
    results: List<AppEntry>,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    onQueryChange: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    // Focusing the field brings up the keyboard. Calling show() as well made it open
    // before the field was connected, at the wrong height, and then resize (a visible jump).
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(open) {
        if (open) {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    val dismissDistance = with(LocalDensity.current) { 56.dp.toPx() }
    val colors = MaterialTheme.colorScheme

    Column(
        modifier
            .fillMaxSize()
            .statusBarsPadding()
            // The larger of navigation bar and keyboard, never both: stacking the two paddings
            // overshot by the nav-bar height while the keyboard slid in, then snapped back.
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            // Swipe down anywhere closes the search. Taps still reach the results.
            .pointerInput(open) {
                if (!open) return@pointerInput
                var dragged = 0f
                detectVerticalDragGestures(onDragStart = { dragged = 0f }) { change, dy ->
                    dragged += dy
                    if (dragged > dismissDistance) {
                        change.consume()
                        dragged = Float.NEGATIVE_INFINITY
                        onDismiss()
                    }
                }
            },
    ) {
        // Tapping the empty space above the results dismisses the search.
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                )
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.End,
        ) {
            if (query.isNotBlank() && results.isEmpty()) {
                Text(
                    stringResource(R.string.no_match),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            // Best match at the bottom, right above the search bar, closest to your thumb.
            results.asReversed().forEach { app ->
                // Keyed by app, so a row never briefly shows another app's icon as the list shrinks.
                key(app.key) {
                    AppRow(
                        app = app,
                        isDefault = app == results.first(),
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
            // Same gap to the keyboard as to the screen edges.
            modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 16.dp),
        )
    }
}

/**
 * One result: label then icon, right-aligned. The top match ([isDefault]) sits on a
 * tonal pill, showing that Enter opens it.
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
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .background(if (isDefault) colors.secondaryContainer else Color.Transparent, CircleShape)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = 24.dp, end = RowInset, top = RowInset, bottom = RowInset),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            app.label,
            style = MaterialTheme.typography.titleLarge,
            color = if (isDefault) colors.onSecondaryContainer else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
        Spacer(Modifier.width(16.dp))
        Box(Modifier.size(IconSize)) {
            icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(IconSize)) }
        }
    }
}

/**
 * A Material 3 search bar laid out like a result row: text right-aligned, the search icon
 * in the same 40dp slot as the app icons, so everything lines up on the right.
 */
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onGo: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val textStyle = MaterialTheme.typography.titleLarge.merge(TextStyle(textAlign = TextAlign.End))
    Surface(
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .height(IconSize + RowInset * 2),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 4.dp, end = RowInset),
        ) {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Filled.Close, contentDescription = "Clear", tint = colors.onSurfaceVariant)
                }
            } else {
                Spacer(Modifier.width(20.dp))
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                if (query.isEmpty()) {
                    Text(
                        stringResource(R.string.search_placeholder),
                        style = textStyle,
                        color = colors.onSurfaceVariant,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = textStyle.merge(TextStyle(color = colors.onSurface)),
                    cursorBrush = SolidColor(colors.primary),
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Go,
                    ),
                    keyboardActions = KeyboardActions(onGo = { onGo() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
            }
            Spacer(Modifier.width(16.dp))
            Box(Modifier.size(IconSize), contentAlignment = Alignment.Center) {
                Icon(Icons.Filled.Search, contentDescription = null, tint = colors.onSurfaceVariant)
            }
        }
    }
}

/** App icon size, and the gap around it: equal on the top, bottom and right of every row. */
private val IconSize = 40.dp
private val RowInset = 8.dp
