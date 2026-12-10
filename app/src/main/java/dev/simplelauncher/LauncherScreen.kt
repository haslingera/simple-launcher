package dev.simplelauncher

import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.material3.Text

private val shadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 10f)
private val baseText = TextStyle(color = Color.White, shadow = shadow)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LauncherScreen(
    vm: LauncherViewModel,
    resetSignal: Int,
    blurAvailable: Boolean,
    onBackdropProgress: (Float) -> Unit,
    onRequestLocation: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val density = LocalDensity.current

    // 0 = plain wallpaper, 1 = blurred + darkened with search open. Follows the finger while swiping.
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
        scope.launch { progress.animateTo(1f, spring(stiffness = 400f)) }
    }

    fun close(animate: Boolean = true) {
        searchOpen = false
        launching = false
        vm.setQuery("")
        keyboard?.hide()
        scope.launch { if (animate) progress.animateTo(0f, tween(220)) else progress.snapTo(0f) }
    }

    fun launchApp(app: AppEntry) {
        launching = true
        vm.launch(app)
        // The search is cleared in onStop, once the app covers the launcher.
    }

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) close(animate = false)
    }

    // Dismissing the keyboard closes the search: the search bar lives on top of it.
    val imeVisible = WindowInsets.isImeVisible
    var imeWasShown by remember { mutableStateOf(false) }
    LaunchedEffect(imeVisible, searchOpen) {
        when {
            !searchOpen -> imeWasShown = false
            imeVisible -> imeWasShown = true
            imeWasShown && !launching -> close()
        }
    }

    BackHandler(enabled = searchOpen) { close() }
    BackHandler(enabled = !searchOpen) { /* Home has nowhere to go back to. */ }

    val maxDim = if (blurAvailable) 0.45f else 0.7f

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = progress.value * maxDim))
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
            modifier = Modifier.graphicsLayer {
                alpha = (1f - progress.value * 1.6f).coerceIn(0f, 1f)
                translationY = -progress.value * with(density) { 48.dp.toPx() }
            },
        )

        AnimatedVisibility(visible = searchOpen, enter = fadeIn(tween(150)), exit = fadeOut(tween(120))) {
            SearchContent(
                query = query,
                results = results,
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
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(60_000L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val is24h = DateFormat.is24HourFormat(context)
    val locale = Locale.getDefault()
    val timeText = now.format(DateTimeFormatter.ofPattern(if (is24h) "HH:mm" else "h:mm", locale))
    val dateText = now.format(
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "EEEEdMMMM"), locale)
    )

    Column(
        modifier
            .fillMaxSize()
            .systemBarsPadding()
            .padding(horizontal = 32.dp),
    ) {
        Spacer(Modifier.height(72.dp))
        Text(timeText, style = baseText.copy(fontSize = 84.sp, fontWeight = FontWeight.Thin, letterSpacing = (-2).sp))
        Text(dateText, style = baseText.copy(fontSize = 20.sp, fontWeight = FontWeight.Light))
        Spacer(Modifier.height(6.dp))
        when {
            weather != null -> Text(
                listOfNotNull("${weather.temperature}${weather.unit}", weather.description.ifEmpty { null }, weather.place)
                    .joinToString("  ·  "),
                style = baseText.copy(fontSize = 18.sp, fontWeight = FontWeight.Light, color = Color.White.copy(alpha = 0.85f)),
            )
            !hasLocationPermission -> Text(
                "tap to show weather",
                style = baseText.copy(fontSize = 16.sp, color = Color.White.copy(alpha = 0.6f)),
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onRequestLocation,
                ),
            )
        }

        Spacer(Modifier.weight(1f))

        val pulse by rememberInfiniteTransition(label = "hint").animateFloat(
            initialValue = 0.45f,
            targetValue = 0.85f,
            animationSpec = infiniteRepeatable(tween(1800), RepeatMode.Reverse),
            label = "hintAlpha",
        )
        Text(
            "⌃",
            textAlign = TextAlign.Center,
            style = baseText.copy(fontSize = 18.sp, color = Color.White.copy(alpha = pulse)),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            stringResource(R.string.swipe_hint),
            textAlign = TextAlign.Center,
            style = baseText.copy(fontSize = 15.sp, letterSpacing = 0.5.sp, color = Color.White.copy(alpha = pulse)),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(28.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SearchContent(
    query: String,
    results: List<AppEntry>,
    onQueryChange: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onAppInfo: (AppEntry) -> Unit,
    onDismiss: () -> Unit,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Tapping anywhere above the results dismisses the search.
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
            contentAlignment = Alignment.BottomStart,
        ) {
            if (query.isNotBlank() && results.isEmpty()) {
                Text(
                    stringResource(R.string.no_match),
                    style = baseText.copy(fontSize = 18.sp, color = Color.White.copy(alpha = 0.5f)),
                    modifier = Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                )
            }
            // Best match sits right above the search bar, closest to your thumb.
            LazyColumn(reverseLayout = true, verticalArrangement = Arrangement.Bottom) {
                items(results, key = { "${it.component.flattenToString()}#${it.user.hashCode()}" }) { app ->
                    Text(
                        app.label,
                        style = baseText.copy(fontSize = 26.sp, fontWeight = FontWeight.Light),
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { onLaunch(app) },
                                onLongClick = { onAppInfo(app) },
                            )
                            .padding(horizontal = 32.dp, vertical = 12.dp),
                    )
                }
            }
        }

        BasicTextField(
            value = query,
            onValueChange = onQueryChange,
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 18.sp),
            cursorBrush = SolidColor(Color.White),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(onGo = { results.firstOrNull()?.let(onLaunch) }),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .focusRequester(focus),
            decorationBox = { inner ->
                Box(
                    Modifier
                        .background(Color.White.copy(alpha = 0.14f), RoundedCornerShape(28.dp))
                        .padding(horizontal = 22.dp, vertical = 16.dp),
                ) {
                    if (query.isEmpty()) {
                        Text(
                            stringResource(R.string.search_placeholder),
                            style = TextStyle(color = Color.White.copy(alpha = 0.5f), fontSize = 18.sp),
                        )
                    }
                    inner()
                }
            },
        )
    }
}
