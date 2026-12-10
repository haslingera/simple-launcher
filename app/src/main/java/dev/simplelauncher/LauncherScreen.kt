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
    onExpandNotifications: () -> Unit,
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

    // The wallpaper only dims (no blur) behind the sheet; a light one dims more so the clock,
    // which stays visible above the sheet, keeps its contrast.
    val maxDim = if (wallpaperColors.isLight) 0.5f else 0.3f
    val scrim = MaterialTheme.colorScheme.scrim

    // Where things are, for moving the clock into the middle of the space above the sheet.
    var rootHeight by remember { mutableFloatStateOf(0f) }
    var sheetHeight by remember { mutableFloatStateOf(0f) }
    var clockCenter by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { rootHeight = it.height.toFloat() }
            .background(scrim.copy(alpha = progress.value * maxDim))
            .pointerInput(searchOpen) {
                if (searchOpen) return@pointerInput
                val distance = size.height * 0.3f
                val pullDown = 48.dp.toPx()
                val velocity = VelocityTracker()
                var downward = 0f
                var shadeOpened = false
                detectVerticalDragGestures(
                    onDragStart = {
                        velocity.resetTracking()
                        downward = 0f
                        shadeOpened = false
                    },
                    onDragEnd = {
                        val vy = velocity.calculateVelocity().y
                        if (progress.value > 0.35f || vy < -1200f) open() else close()
                    },
                    onDragCancel = { close() },
                ) { change, dy ->
                    velocity.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    if (progress.value == 0f && dy > 0f) {
                        // Pulling down on the home screen opens the notification shade.
                        downward += dy
                        if (downward > pullDown && !shadeOpened) {
                            shadeOpened = true
                            onExpandNotifications()
                        }
                    } else {
                        downward = 0f
                        scope.launch { progress.snapTo((progress.value - dy / distance).coerceIn(0f, 1f)) }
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
                    // Until the sheet has been measured (mid-swipe), aim for just above the middle.
                    val sheetTop = if (sheetHeight > 0f) rootHeight - sheetHeight else rootHeight * 0.55f
                    translationY = progress.value * (sheetTop / 2f - clockCenter)
                },
            hintModifier = Modifier.graphicsLayer { alpha = (1f - progress.value * 2.5f).coerceIn(0f, 1f) },
        )

        // The sheet follows the finger while swiping up, and stays composed until the keyboard is
        // fully gone, so the text field never disconnects from it while it is still animating.
        val imeShowing = WindowInsets.ime.getBottom(density) > 0
        if (searchOpen || imeShowing || progress.value > 0f) {
            SearchContent(
                open = searchOpen,
                modifier = Modifier,
                sheetModifier = Modifier
                    .onSizeChanged { sheetHeight = it.height.toFloat() }
                    .graphicsLayer { translationY = (1f - progress.value) * size.height },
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchContent(
    open: Boolean,
    modifier: Modifier,
    sheetModifier: Modifier,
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

    Box(
        modifier
            .fillMaxSize()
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
        // Tapping anywhere above the sheet dismisses the search.
        Box(
            Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    enabled = open,
                    onClick = onDismiss,
                ),
        )

        // A Material 3 bottom sheet holding the results and the search bar. It reaches behind
        // the keyboard, so it rides up with it.
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = colors.surfaceContainerLow,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(sheetModifier),
        ) {
            Column {
                // Drag handle: also hints that swiping down closes it.
                Box(
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(top = 16.dp, bottom = 8.dp)
                        .size(width = 32.dp, height = 4.dp)
                        .background(colors.onSurfaceVariant.copy(alpha = 0.4f), CircleShape),
                )
                Column(Modifier.padding(horizontal = 4.dp)) {
                    if (query.isNotBlank() && results.isEmpty()) {
                        Text(
                            stringResource(R.string.no_match),
                            style = MaterialTheme.typography.bodyLarge,
                            color = colors.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                        )
                    }
                    // Best match at the bottom, right above the search bar, closest to your thumb.
                    results.asReversed().forEach { app ->
                        // Keyed by app, so a row never briefly shows another app's icon.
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
                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 16.dp),
                )
                // The larger of navigation bar and keyboard, never both (stacking them overshot).
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars.union(WindowInsets.ime)))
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
