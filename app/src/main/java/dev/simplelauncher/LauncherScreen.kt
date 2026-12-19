package dev.simplelauncher

import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.material3.Switch
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.res.colorResource
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.Popup
import android.text.format.DateFormat
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.material3.AlertDialog
import androidx.compose.animation.core.spring
import kotlin.math.pow
import androidx.compose.ui.graphics.lerp
import androidx.compose.material3.RadioButton
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.platform.LocalView
import kotlin.math.abs
import kotlin.math.exp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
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
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.systemGestures
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.compositeOver
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.PI
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.contentColorFor
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.InputTransformation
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
import androidx.compose.ui.graphics.Shape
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
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onInterceptKeyBeforeSoftKeyboard
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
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
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.animation.core.animate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collectLatest
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import android.os.SystemClock
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.ui.graphics.TransformOrigin
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import android.provider.Settings
import android.content.Intent
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Material 3 "emphasized" easing, for closing. */
private val Emphasized = CubicBezierEasing(0.2f, 0f, 0f, 1f)

/** A gentle overshoot: used for opening and for springing back, so both settle with a small bounce. */
private val Bounce = CubicBezierEasing(0.34f, 1.18f, 0.64f, 1f)

/** The cards' pop-in: a soft settle with the slightest overshoot. */

/** Default close length (back, tap outside); a swipe down uses the finger's speed instead. */
private const val CLOSE_MS = 220

/** Rubber band: how far the home screen can be pulled at most, and how quickly it stiffens. */
private val BandMax = 40.dp
private val BandStiffness = 140.dp

/** Pull this far to arm the swipe (haptic tick); let go to open. */
private val ArmDistance = 130.dp

/** The cards go ahead of the search bar by this factor while pulling. */
private const val CARDS_LEAD = 1.25f

/** 4.5 rows visible: the top half-row is cut off, showing that there is more to scroll to. */
private val RowHeight = 60.dp
/** Results that don't fit fold into a stack of their icons above the rows ("7 more"). */
private val StackHeight = 60.dp
private val ListHeight = StackHeight + RowHeight * 4
private const val STACK_ICONS = 2
/** The vertical pile: the front icon's size, how much smaller each one behind it is, and how
 *  far each peeks out above the one in front. */
private val PileFront = 34.dp
private const val PILE_SHRINK = 0.78f
private val PilePeek = 5.dp
/** Pulling down this far on the home screen arms the notification shade. */
private val ShadeArmDistance = 96.dp

/** The bar's spring when opening and closing: a little overshoot past its spot, settling
 *  softly (damping for ~4% overshoot; ~600 ms in all, as in the mock-up). */
/** Closing's last stretch: takes over from the keyboard at its speed and dips about 4-5% past home. */
private val DipSpring = spring<Float>(dampingRatio = 0.47f, stiffness = 700f)
private val BarSpring = spring<Float>(dampingRatio = 0.72f, stiffness = 516f)
/** Taps outside the results this soon after opening don't close the search (a double tap on the bar). */
private const val DOUBLE_TAP_MS = 400L

/** Coming out of the search, the cards fade in over this last share of the keyboard's way down (from halfway). */
private const val CARDS_FADE_IN = 0.5f

/** Size of a folded icon at stack depth [d] (0 = front). */
private fun pileSize(d: Float): Dp = PileFront * PILE_SHRINK.pow(d)

/** Centre (from the stack's top) of a folded icon at depth [d]: the pile is centred in the stack. */
private fun pileCentre(d: Float): Dp {
    val pileTop = (StackHeight - (PileFront + PilePeek * (STACK_ICONS - 1))) / 2
    return pileTop + PilePeek * (STACK_ICONS - 1) - PilePeek * d + pileSize(d) / 2
}

/** Search bar (56dp) plus its 8dp gap above and 16dp gap below. */
private val BarHeight = 56.dp
private val BarGap = 16.dp
private val BarBlock = 80.dp

/** Once the search is open, the bar is as wide as the result rows. */
private val OpenInset = 12.dp

/** Bento cards: weather takes at least this share of the row, more if its label needs it. */
private val CardHeight = 84.dp
private const val WEATHER_SHARE = 0.4f
/** The least the screen time card keeps when weather grows: its value and "Screen time". */
private val ScreenTimeMinWidth = 150.dp
private val CardGap = 8.dp

/**
 * How long an animation over [distanceDp] takes after a release at [velocityDpPerMs]: it carries
 * on at about the finger's speed, so a flick is quick and a slow pull glides.
 */
private fun durationFor(velocityDpPerMs: Float, distanceDp: Float): Int {
    val speed = maxOf(abs(velocityDpPerMs), 0.6f)
    return (0.7f * distanceDp / speed).toInt().coerceIn(140, 380)
}

/** "2h 14m", "3h", "14m" (in the app's language). */
@Composable
internal fun formatDuration(ms: Long): String = formatDuration(LocalContext.current.resources, ms)

internal fun formatDuration(res: android.content.res.Resources, ms: Long): String {
    val minutes = (ms / 60_000).toInt()
    return when {
        minutes < 60 -> res.getString(R.string.duration_m, minutes)
        minutes % 60 == 0 -> res.getString(R.string.duration_h, minutes / 60)
        else -> res.getString(R.string.duration_hm, minutes / 60, minutes % 60)
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun LauncherScreen(
    vm: LauncherViewModel,
    resetSignal: Int,
    /** Bumped whenever the home screen comes back into view (unlock, back from an app or recents). */
    returnSignal: Int,
    /** Bumped when home is pressed while the launcher is already on screen. */
    homeSignal: Int = 0,
    wallpaperColors: WallpaperTextColors,
    onBackdropProgress: (Float) -> Unit,
    onRequestLocation: () -> Unit,
    onExpandNotifications: () -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val density = LocalDensity.current
    val view = LocalView.current
    val colors = MaterialTheme.colorScheme

    // 0 = home, 1 = search open. Driven by animations only; while dragging, only the rubber band moves.
    val progress = remember { Animatable(0f) }
    // How far the finger has pulled up (px). Shown through the rubber band, never 1:1.
    // While the finger is down it is plain state (set synchronously, so no update can land after
    // the release and cancel the spring-back); after release, an animation takes it back to 0.
    var dragging by remember { mutableStateOf(false) }
    var dragPull by remember { mutableFloatStateOf(0f) }
    val pullAnim = remember { Animatable(0f) }
    fun pullValue() = if (dragging) dragPull else pullAnim.value
    fun release(durationMs: Int) {
        val from = dragPull
        dragging = false
        dragPull = 0f
        scope.launch {
            pullAnim.snapTo(from)
            pullAnim.animateTo(0f, tween(durationMs, easing = Bounce))
        }
    }
    var armed by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var launching by remember { mutableStateOf(false) }
    var forecastOpen by remember { mutableStateOf(false) }

    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val appTimes by vm.appTimes.collectAsStateWithLifecycle()
    val weather by vm.weather.collectAsStateWithLifecycle()
    val appOpens by vm.appOpens.collectAsStateWithLifecycle()
    val engine by vm.engine.collectAsStateWithLifecycle()
    val screenTime by vm.screenTime.collectAsStateWithLifecycle()
    val favourite by vm.favourite.collectAsStateWithLifecycle()
    val showWeather by vm.showWeather.collectAsStateWithLifecycle()
    val showScreenTime by vm.showScreenTime.collectAsStateWithLifecycle()
    val pausedApps by vm.pausedApps.collectAsStateWithLifecycle()
    val weekly by vm.weekly.collectAsStateWithLifecycle()
    // Typing "settings" (or the words for it in the app's language) offers Simple Launcher's settings.
    val settingsWords = stringResource(R.string.settings_keywords)
    val settingsMatch = remember(query, settingsWords) { matchesSettings(query, settingsWords) }
    // A suggestion to pause the top match, and the line that replaces it once answered.
    var suggestNote by remember { mutableStateOf<String?>(null) }
    val topMatch = results.firstOrNull()
    var suggestAnswered by remember { mutableIntStateOf(0) }
    val suggestion = remember(topMatch?.key, query.isBlank(), settingsMatch, pausedApps, appTimes, suggestAnswered) {
        if (query.isBlank() || settingsMatch) null else vm.suggestionFor(topMatch)
    }
    LaunchedEffect(suggestion?.app?.key) { suggestion?.let { vm.suggestionShown(it.app) } }
    LaunchedEffect(suggestNote) {
        if (suggestNote != null) {
            delay(2600)
            suggestNote = null
        }
    }
    val context = LocalContext.current
    // Whether our search field has focus, and whether the bar should still ride on the keyboard
    // after the search closed (until the keyboard is gone).
    var fieldFocused by remember { mutableStateOf(false) }
    var closingWithKeyboard by remember { mutableStateOf(false) }
    // True from leaving the home screen until it is back and settled: keyboard reports in
    // between belong to other apps.
    var away by remember { mutableStateOf(false) }
    // The keyboard is on its way down (back, swipe down) while the search is still open: the
    // search only closes once the keyboard is gone, but the cards start popping in on the way.
    var keyboardLeaving by remember { mutableStateOf(false) }
    // Bumped by open(): the field takes focus and asks for the keyboard (see SearchContent).
    var openSignal by remember { mutableIntStateOf(0) }
    // When the search last opened: a tap right after is the second tap of a double tap on the
    // bar (which has moved up by then), not a tap to close.
    var openedAt by remember { mutableLongStateOf(0L) }

    // The engine picker: null = hidden, "" = opened from the home screen, else a search to run
    // once an engine is picked (first web search).
    var pickerFor by remember { mutableStateOf<String?>(null) }

    // The pause screen's opacity: it fades in over whatever is on screen (usually the search).
    val pauseVeil = remember { Animatable(0f) }

    val currentProgressCallback by rememberUpdatedState(onBackdropProgress)
    LaunchedEffect(Unit) {
        // The pause screen is a solid surface too: the bar icons follow it like the search's.
        snapshotFlow { maxOf(progress.value, pauseVeil.value).coerceIn(0f, 1f) }.collect { currentProgressCallback(it) }
    }

    // Screen time keeps counting while the launcher is visible.
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            vm.refreshScreenTime()
        }
    }

    var rootHeight by remember { mutableFloatStateOf(0f) }

    // Top of the cards (the home group): long presses below it belong to the cards and bar.

    val homeTop = remember { floatArrayOf(Float.MAX_VALUE) }
    // The keyboard's height, remembered from its last appearance, so the screen-time block can
    // head for its final spot before the keyboard has finished (or even started) sliding in.
    val imeTargetBottom = WindowInsets.imeAnimationTarget.getBottom(density)
    // The keyboard's height once it has been at rest for a moment. While sliding in (above all
    // when reopening while it was still going down) the keyboard briefly reports a taller height
    // than it shows (its other layout). Used for the layout, that made the screen time sit too
    // high and drop once the keyboard settled, and lifted the bar too high: both jumps.
    // The keyboard's live height is read only where it is used (effects, layer blocks), never
    // in composition: read here, it recomposed the whole screen on every frame of the keyboard's
    // slide, and the keyboard slides on every open and close.
    val imeInsets = WindowInsets.ime
    fun liveImeNow(): Float = imeInsets.getBottom(density).toFloat()
    val imeTargetInsets = WindowInsets.imeAnimationTarget
    fun imeTargetNow(): Float = imeTargetInsets.getBottom(density).toFloat()
    var restingKeyboard by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        snapshotFlow { liveImeNow() to imeTargetNow() }.collectLatest { (live, target) ->
            if (live > 0f && kotlin.math.abs(live - target) < 2f) {
                delay(250)
                restingKeyboard = live
            }
        }
    }
    // How far the bar is raised by its own spring (px above home), see ownLift().
    val barSpring = remember { Animatable(0f) }
    var closeKick by remember { mutableIntStateOf(0) }
    var closeBounce by remember { mutableStateOf(false) }
    // Closing: the bar stays on the keyboard until the spring takes over at the bottom.
    var barHandedOff by remember { mutableStateOf(true) }
    val shownLift = remember { FloatArray(1) }
    // The keyboard's speed when a back swipe hands the close over (px/s, negative = down).
    var closeVelocity by remember { mutableFloatStateOf(0f) }
    var keyboardHeight by remember { mutableFloatStateOf(0f) }
    if (restingKeyboard > 0f) keyboardHeight = restingKeyboard
    else if (imeTargetBottom > 0) keyboardHeight = imeTargetBottom.toFloat()
    val navBarHeight = WindowInsets.navigationBars.getBottom(density).toFloat()
    val openBottom = maxOf(navBarHeight, if (keyboardHeight > 0f) keyboardHeight else rootHeight * 0.38f)

    // Side margin on the home screen: the same as the gap from the bar to the bottom of the screen.
    val homeInset = BarGap + with(density) { navBarHeight.toDp() }

    /** The same tick as pulling past the threshold, for opening the search with a tap. */
    fun tapTick() {
        view.performHapticFeedback(
            if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
            else HapticFeedbackConstants.CONTEXT_CLICK,
        )
    }

    fun open(durationMs: Int) {
        // Already open (e.g. the tap that focused the field after the bar's own tap opened it).
        if (searchOpen && !keyboardLeaving) return
        openSignal++
        openedAt = SystemClock.uptimeMillis()
        // The bar springs up to its spot on the keyboard (once the keyboard's height is known).
        if (restingKeyboard > 0f) scope.launch {
            // Start from where the bar is on screen (reopening mid-close must not jump).
            barSpring.snapTo(shownLift[0])
            barSpring.animateTo(maxOf(navBarHeight, restingKeyboard) - navBarHeight, BarSpring)
        }
        searchOpen = true
        keyboardLeaving = false
        closingWithKeyboard = false
        away = false
        scope.launch { progress.animateTo(1f, tween(durationMs, easing = Bounce)) }
        release(durationMs)
    }

    fun close(durationMs: Int = CLOSE_MS, animate: Boolean = true, bounce: Boolean = animate) {
        searchOpen = false
        keyboardLeaving = false
        // The bar rides down on the keyboard and springs past home at the end (see the closing
        // effect below); without a bounce it simply goes home.
        closeBounce = bounce
        barHandedOff = false
        closeKick++
        closingWithKeyboard = animate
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

    // An app that pauses before opening: the pause screen is up, with what to open after it.
    var pausing by remember { mutableStateOf<PauseRequest?>(null) }

    /** Opens [app] (or one of its shortcuts) at once, or after the pause if it has one. */
    fun launchOrPause(app: AppEntry, go: () -> Boolean) {
        if (launching || pausing != null) return
        if (vm.isPaused(app)) {
            vm.refreshScreenTime()
            pausing = PauseRequest(app) {
                launching = true
                // Launched, the pause stays up until the app covers it (cleared on leaving);
                // otherwise it goes now.
                if (!go()) {
                    launching = false
                    pausing = null
                    scope.launch { pauseVeil.snapTo(0f) }
                }
            }
            // One motion: the keyboard starts down at once while the pause fades in quickly over
            // the search; the pause's own layout follows the keyboard from there. The search
            // itself (it doesn't follow this keyboard; see above) closes once covered: either
            // way, what comes next is home or the app.
            keyboard?.hide()
            scope.launch {
                pauseVeil.animateTo(1f, tween(PAUSE_FADE_IN_MS, easing = LinearOutSlowInEasing))
                if (searchOpen) close(animate = false)
            }
            return
        }
        launching = true
        // On success the search is cleared in onStop, once the app covers the launcher.
        if (!go()) launching = false
    }

    // Opened from the search: the search learns it for what was typed (see PickMemory).
    fun launchApp(app: AppEntry) {
        // What was typed, now: the search may have closed by the time the pause lets it open.
        val typed = if (searchOpen) vm.query.value else ""
        launchOrPause(app) {
            vm.learnPick(app, typed)
            vm.launch(app)
        }
    }

    val appMenu = remember(vm) {
        AppMenu(
            shortcuts = vm::shortcuts,
            shortcutIcon = vm::shortcutIcon,
            onShortcut = { app, shortcut -> launchOrPause(app) { vm.startShortcut(shortcut) } },
            onAppInfo = vm::openAppInfo,
            canUninstall = vm::canUninstall,
            onUninstall = vm::uninstall,
            isPaused = vm::isPaused,
            onTogglePause = vm::togglePause,
            isFavourite = vm::isFavourite,
            onToggleFavourite = vm::toggleFavourite,
        )
    }

    LaunchedEffect(resetSignal) {
        if (resetSignal > 0) {
            close(animate = false)
            closingWithKeyboard = false
            // Leaving: drop the field's focus right away, so coming back never brings the
            // keyboard (and with it the search) up on its own.
            away = true
            focusManager.clearFocus(force = true)
            dragging = false
            dragPull = 0f
            pullAnim.snapTo(0f)
            armed = false
            forecastOpen = false
            pausing = null
            pauseVeil.snapTo(0f)
        }
    }

    // The keyboard's height became known (or changed) while open: the spring's resting spot too.
    LaunchedEffect(restingKeyboard) {
        if (searchOpen && restingKeyboard > 0f && !barSpring.isRunning) {
            barSpring.snapTo(maxOf(navBarHeight, restingKeyboard) - navBarHeight)
        }
    }

    // Home while already here: close the search the way back does, animated with the keyboard.
    LaunchedEffect(homeSignal) {
        if (homeSignal == 0) return@LaunchedEffect
        forecastOpen = false
        if (searchOpen) close()
        if (dragging || pullAnim.value != 0f) {
            dragging = false
            release(CLOSE_MS)
        }
    }

    // While the search is open, the background follows the keyboard: as it slides down (back,
    // or a predictive back swipe still in progress) the background fades with it, and if the
    // swipe is cancelled and the keyboard comes back up, so does the background. The search
    // only closes once the keyboard is fully gone.
    LaunchedEffect(searchOpen) {
        if (!searchOpen) return@LaunchedEffect
        // The keyboard's settled height. Some keyboards overshoot while sliding in and then settle
        // a little lower; measuring against the overshoot made the background dip for a frame
        // right after opening (a visible colour flicker). So only a height the keyboard has come
        // to rest at counts.
        var settled = 0f
        var lastLive = -1f
        var lastNanos = 0L
        var speed = 0f
        snapshotFlow { liveImeNow() to imeTargetNow() }.collect { (live, target) ->
            val now = System.nanoTime()
            if (lastLive >= 0f && now > lastNanos && live < lastLive) speed = (live - lastLive) / ((now - lastNanos) / 1e9f)
            lastLive = live
            lastNanos = now
            // Opening an app, or the pause before one: the keyboard goes, the search stays put.
            if (launching || pausing != null) return@collect
            if (target > 0f && kotlin.math.abs(live - target) < 2f) settled = live
            if (settled <= 0f || progress.isRunning) return@collect
            val hiding = target <= 0f || live < settled * 0.85f
            keyboardLeaving = hiding
            if (!hiding) {
                // Up, still settling, or back up after a cancelled back swipe: fully shown.
                if (progress.value != 1f) progress.snapTo(1f)
            } else {
                // Going down: follow it, and close once it is gone.
                progress.snapTo((live / settled).coerceIn(0f, 1f))
                // Nearly down: close now, so the bar's spring carries on at the keyboard's speed
                // (waiting for the keyboard to be gone made the bounce start after a stop).
                if (live <= settled * 0.2f) {
                    closeVelocity = speed
                    close(bounce = true)
                }
            }
        }
    }

    // Closing: the bar rides on the keyboard as it slides down. Near the bottom it hands over to
    // the spring, carrying the keyboard's speed, so it dips a little below home and settles
    // back. Holding the bar on the keyboard for the whole spring swallowed the bounce.
    LaunchedEffect(closeKick) {
        if (closeKick == 0) return@LaunchedEffect
        val resting = restingKeyboard
        if (!closeBounce || resting <= 0f) {
            barSpring.snapTo(0f)
            barHandedOff = true
            return@LaunchedEffect
        }
        val full = maxOf(navBarHeight, resting) - navBarHeight
        fun raise() = maxOf(navBarHeight, minOf(liveImeNow(), resting)) - navBarHeight
        // Ride the keyboard down, measuring its speed. Near the bottom, the spring takes over
        // at that speed, so the motion carries straight on into the dip, without a stop.
        // Closed again before the keyboard had caught up with the bar (quick open and close):
        // spring down from where the bar is, instead of dropping it onto the keyboard.
        val shown = shownLift[0]
        if (raise() < shown - 4f) {
            barSpring.snapTo(shown)
            barHandedOff = true
            closeVelocity = 0f
            barSpring.animateTo(0f, DipSpring)
            return@LaunchedEffect
        }
        var last = raise()
        var lastT = withFrameNanos { it }
        val start = lastT
        var vel = 0f
        barSpring.snapTo(last)
        while (last > full * 0.2f && lastT - start < 800_000_000L) {
            val t = withFrameNanos { it }
            if (searchOpen) return@LaunchedEffect
            val r = raise()
            val dt = (t - lastT) / 1e9f
            if (dt > 0f && r < last) vel = (r - last) / dt
            last = r
            lastT = t
            barSpring.snapTo(r)
        }
        if (searchOpen) return@LaunchedEffect
        if (vel == 0f) vel = closeVelocity
        closeVelocity = 0f
        barHandedOff = true
        barSpring.animateTo(0f, DipSpring, initialVelocity = vel.coerceIn(-4f * full, -1f * full))
    }

    // The cards: they fade away when the search opens. Coming out of the search they ride down
    // on top of the bar and fade in over the keyboard's last stretch (see BentoCards' alpha).
    val cardsVisible = remember { Animatable(1f) }
    val showCards = !searchOpen || keyboardLeaving
    LaunchedEffect(showCards) {
        if (showCards) cardsVisible.snapTo(1f) else cardsVisible.animateTo(0f, tween(120))
    }

    // The keyboard came up for the bar while the search is closed (e.g. a tap on a bar that
    // kept its focus): open, so the screen never shows a keyboard over the home screen.
    // Back on the home screen: once no keyboard is reported any more, keyboard changes are ours
    // again. And after closing, the bar stops riding on the keyboard once it is gone.
    LaunchedEffect(returnSignal) {
        snapshotFlow { liveImeNow() }.first { it <= 0f }
        away = false
    }
    LaunchedEffect(closingWithKeyboard) {
        if (!closingWithKeyboard) return@LaunchedEffect
        snapshotFlow { liveImeNow() }.first { it <= 0f }
        closingWithKeyboard = false
    }

    // Our keyboard coming up while the search is closed is a late request (the field asked
    // for it, then the search closed before it arrived): send it away again. Opening the search
    // for it reopened the search after a quick back. Every way of opening asks for the keyboard
    // itself (see open()). Only our own field: coming home from an app whose keyboard was up,
    // the system can briefly report that keyboard to the launcher too.
    LaunchedEffect(imeTargetBottom > 0) {
        if (imeTargetBottom > 0 && !searchOpen && fieldFocused && !away) keyboard?.hide()
    }

    // Back without a keyboard on screen (with one, the keyboard hides first; see above).
    BackHandler(enabled = searchOpen) { close() }
    BackHandler(enabled = !searchOpen) { /* Home has nowhere to go back to. */ }

    // The bottom edge where the system's home/recents swipe starts (at least 32dp).
    val bottomGestureZone = maxOf(
        WindowInsets.systemGestures.getBottom(density),
        WindowInsets.navigationBars.getBottom(density),
        with(density) { 32.dp.roundToPx() },
    ).toFloat()

    val bandMaxPx = with(density) { BandMax.toPx() }
    val bandStiffnessPx = with(density) { BandStiffness.toPx() }
    fun band(pullPx: Float) = bandMaxPx * (1f - exp(-maxOf(pullPx, 0f) / bandStiffnessPx))

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { rootHeight = it.height.toFloat() }
            // Searching: a solid surface colour from the palette fades in over the wallpaper.
            // Drawn (not composed) from the progress, so the fade doesn't recompose every frame.
            .drawBehind { drawRect(colors.surface, alpha = progress.value.coerceIn(0f, 1f)) }
            // Long-press the home screen for the settings (the web search engine).
            // Neither while the pause is up: it covers the screen, and its buttons need the
            // touches (see PauseScreen).
            // Restarted on every return (returnSignal): the long press that opened the settings
            // can leave the detector waiting for a finger-up that never arrives once another
            // window took over, and then no later long press was seen.
            //
            // Watched before anything under the finger gets the touch (Initial pass) and without
            // taking it, so nothing laid out over the empty screen can swallow it. Only above
            // the cards and the bar: those have their own taps and long presses.
            .pointerInput(searchOpen, pausing != null, returnSignal) {
                if (searchOpen || pausing != null) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    if (down.position.y >= homeTop[0]) return@awaitEachGesture
                    val held = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        while (true) {
                            val event = awaitPointerEvent(PointerEventPass.Initial)
                            val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull false
                            if (!change.pressed || event.changes.size > 1 ||
                                (change.position - down.position).getDistance() > viewConfiguration.touchSlop
                            ) return@withTimeoutOrNull false
                        }
                        @Suppress("UNREACHABLE_CODE") false
                    } ?: true
                    if (held) {
                        view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        onOpenSettings()
                    }
                }
            }
            .pointerInput(searchOpen, pausing != null, returnSignal) {
                if (searchOpen || pausing != null) return@pointerInput
                val armAt = ArmDistance.toPx()
                val armDownAt = ShadeArmDistance.toPx()
                val velocity = VelocityTracker()
                var total = 0f
                // Pulling down: armed past the threshold (with a tick), opens the shade on release.
                var armedDown = false
                // Swipes that start in the system's bottom gesture area (home, recents) are the
                // system's, not ours: no rubber band, no opening.
                var ignored = false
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
                fun setArmedDown(value: Boolean) {
                    if (value == armedDown) return
                    armedDown = value
                    tick(value)
                }
                detectVerticalDragGestures(
                    onDragStart = { start ->
                        velocity.resetTracking()
                        total = 0f
                        armedDown = false
                        ignored = start.y > size.height - bottomGestureZone
                    },
                    onDragEnd = {
                        if (ignored) return@detectVerticalDragGestures
                        // Upward speed in dp per millisecond.
                        val v = -velocity.calculateVelocity().y / density.density / 1000f
                        if (total < 0f) {
                            // Pulled down: the notification shade, like the search: past the
                            // threshold, or a quick flick (which ticks now).
                            if (armedDown || (v < -1.2f && -total > 30.dp.toPx())) {
                                if (!armedDown) tick(true)
                                onExpandNotifications()
                            }
                            armedDown = false
                            armed = false
                            release(200)
                            return@detectVerticalDragGestures
                        }
                        val opens = armed || (v > 1.2f && total > 30.dp.toPx())
                        if (opens) {
                            // A quick flick opens without reaching the threshold: tick now instead.
                            if (!armed) tick(true)
                            open(durationFor(v, openBottom / density.density))
                        } else {
                            val ms = durationFor(v, 60f) + 140
                            release(ms)
                        }
                        armed = false
                    },
                    onDragCancel = {
                        armed = false
                        armedDown = false
                        release(300)
                    },
                ) { change, dy ->
                    if (ignored) return@detectVerticalDragGestures
                    velocity.addPosition(change.uptimeMillis, change.position)
                    change.consume()
                    total -= dy
                    if (total < 0f) {
                        // Pulling down on the home screen: the notification shade, on release.
                        setArmed(false)
                        dragging = false
                        dragPull = 0f
                        setArmedDown(-total > armDownAt)
                    } else {
                        setArmedDown(false)
                        dragging = true
                        dragPull = total
                        setArmed(total > armAt)
                    }
                }
            },
    ) {
        // Searching: today's screen time, centred in the space above the results.
        screenTime?.takeIf { showScreenTime }?.let { ms ->
            Box(
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(SafeTop)
                    .padding(bottom = with(density) { openBottom.toDp() } + ListHeight + BarBlock)
                    .graphicsLayer {
                        val p = progress.value.coerceIn(0f, 1f)
                        alpha = ((p - 0.3f) / 0.7f).coerceIn(0f, 1f)
                        translationY = (1f - progress.value) * 24.dp.toPx()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        formatDuration(ms),
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = colors.onSurface,
                    )
                    Text(
                        stringResource(R.string.screen_time_open),
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }

        // Always there: the search bar sits at the bottom of the home screen and rides up with
        // the keyboard. Tapping it, or swiping up, opens the search.
        // Only its flips recompose, not every frame of the keyboard's slide.
        val imeShowing by remember { derivedStateOf { liveImeNow() > 0f } }
        // How far the bar is raised above home (px; below 0 = overshooting below home).
        // It follows its own spring, never below the keyboard's top while the keyboard is up,
        // and the keyboard alone while a back swipe takes the keyboard down.
        fun liftNow(): Float {
            val ownIme = if (searchOpen || closingWithKeyboard) liveImeNow() else 0f
            val kb = if (restingKeyboard > 0f) minOf(ownIme, restingKeyboard) else ownIme
            val kbRaise = maxOf(navBarHeight, kb) - navBarHeight
            val s = barSpring.value
            return when {
                restingKeyboard <= 0f || (searchOpen && keyboardLeaving) -> kbRaise
                // Closing, before the spring takes over: on the keyboard. After: the spring alone
                // (it may slip just behind the last sliver of the keyboard).
                !searchOpen && !barHandedOff -> kbRaise
                !searchOpen -> s
                kbRaise <= 0f -> s
                else -> maxOf(s, kbRaise)
            }
        }
        fun ownLift(): Float = liftNow().also { shownLift[0] = it }
        // 4 rows (and the stack) when today's screen time shows above them; without it, the
        // results may use all the space up to the status bar.
        val statusBarHeight = WindowInsets.statusBarsIgnoringVisibility.getTop(density).toFloat()
        val listHeight = if ((screenTime != null && showScreenTime) || rootHeight == 0f) ListHeight else with(density) {
            (rootHeight - openBottom - statusBarHeight).toDp() - BarBlock - 8.dp
        }.coerceAtLeast(ListHeight)
        SearchContent(
            open = searchOpen,
            listHeight = listHeight,
            imeShowing = imeShowing,
            listAlpha = { progress.value.coerceIn(0f, 1f) },
            barInset = { homeInset + (OpenInset - homeInset) * progress.value.coerceIn(0f, 1f) },
            // The favourite's bubble sits beside the bar at home; opening, the bar widens over it.
            barEndExtra = {
                if (favourite != null) (BubbleSize + CardGap) * (1f - progress.value.coerceIn(0f, 1f)) else 0.dp
            },
            onFieldFocused = { focused ->
                fieldFocused = focused
                if (focused && !searchOpen) { tapTick(); open(CLOSE_MS) }
            },
            openSignal = openSignal,
            // A tap on the bar opens the search, also while it is closing (the keyboard turns
            // around and the bar springs back up from where it is).
            onBarTap = { if (!searchOpen || keyboardLeaving) { tapTick(); open(CLOSE_MS) } },
            onBackBeforeKeyboard = {
                // Only while the keyboard is not at rest: at rest it slides down on back and the
                // search follows it (see above). Coming up or still on its way down, it would
                // take back for itself (cancelling its slide-in), so the search closes now.
                val atRest = imeTargetNow() > 0f && kotlin.math.abs(liveImeNow() - imeTargetNow()) < 2f
                if (searchOpen && !atRest) {
                    close()
                    true
                } else {
                    false
                }
            },
            sheetModifier = Modifier.graphicsLayer {
                // The bar rides on the keyboard itself: the keyboard can start well after our own
                // animation, and a bar driven by our animation ran ahead, then dropped back onto
                // the keyboard (the jump).
                // Only our own keyboard: while closed, a keyboard reported from another app (e.g.
                // when swiping home from one) must not lift the bar.
                val lift = ownLift()
                // The rubber band holds the bar back while pulling up.
                translationY = -band(pullValue()) - lift
            },
            query = query,
            results = results,
            appTimes = appTimes,
            appOpens = appOpens,
            cachedIcon = vm::cachedIcon,
            loadIcon = vm::icon,
            // Keys tapped on a keyboard that is still sliding away belong to no search.
            onQueryChange = { if (searchOpen) vm.setQuery(it) },
            onLaunch = ::launchApp,
            appMenu = appMenu,
            engine = engine,
            onSearchWeb = ::searchTheWeb,
            settingsRow = settingsMatch,
            onOpenSettings = {
                close()
                onOpenSettings()
            },
            suggestion = suggestion?.let { sg ->
                val label = sg.app.label
                val line = if (sg.opensToday >= 2) {
                    pluralStringResource(R.plurals.suggest_opened_today, sg.opensToday, label, sg.opensToday)
                } else {
                    stringResource(R.string.suggest_week, label, formatDuration(sg.weekMillis))
                }
                line + " " + stringResource(R.string.suggest_question)
            },
            suggestNote = suggestNote,
            onSuggestAccept = {
                suggestion?.let { sg ->
                    vm.acceptSuggestion(sg.app)
                    suggestNote = context.getString(R.string.suggest_added, sg.app.label)
                    suggestAnswered++
                }
            },
            onSuggestDecline = {
                suggestion?.let { sg ->
                    vm.declineSuggestion(sg.app)
                    suggestNote = context.getString(R.string.suggest_declined, sg.app.label)
                    suggestAnswered++
                }
            },
            onDismiss = { velocityDpPerMs ->
                when {
                    velocityDpPerMs != null -> close(durationFor(velocityDpPerMs, openBottom / density.density))
                    // The second tap of a double tap on the bar, which has moved up by then.
                    SystemClock.uptimeMillis() - openedAt < DOUBLE_TAP_MS -> Unit
                    else -> close()
                }
            },
        )

        // Home: the bento cards, right above the search bar. Drawn last: the search layer covers
        // the whole screen, and Compose gives a touch only to the topmost sibling under it.
        BentoCards(
            showWeather = showWeather,
            showScreenTime = showScreenTime,
            weather = weather,
            hasLocationPermission = vm.hasLocationPermission(),
            screenTime = screenTime,
            enabled = !searchOpen,
            onWeather = { if (weather != null) forecastOpen = true else onRequestLocation() },
            onScreenTime = vm::openScreenTime,
            modifier = Modifier
                .onGloballyPositioned { homeTop[0] = it.positionInRoot().y }
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(start = homeInset, end = homeInset, bottom = BarBlock)
                .graphicsLayer {
                    // On top of the bar: held by the rubber band, and riding down with the bar
                    // (and keyboard) when the search closes.
                    val lift = ownLift()
                    translationY = -band(pullValue()) * CARDS_LEAD - lift
                },
            visible = {
                // Fade in over the last fifth of the keyboard's way down.
                val lift = ownLift()
                val fadeSpan = (keyboardHeight - navBarHeight).coerceAtLeast(0f) * CARDS_FADE_IN
                val fade = if (lift <= 0f || fadeSpan <= 0f) 1f else ((fadeSpan - lift) / fadeSpan).coerceIn(0f, 1f)
                cardsVisible.value * fade
            },
        )

        // The one favourite app: a bubble beside the bar. It rides with the bar like the cards,
        // shrinks away as the search opens and comes back with the cards.
        favourite?.let { app ->
            FavouriteBubble(
                app = app,
                // Always themed here (when the app has a themed icon), whatever the setting.
                cachedIcon = vm::cachedFavouriteIcon,
                loadIcon = vm::favouriteIcon,
                menu = appMenu,
                enabled = !searchOpen,
                onClick = { launchApp(app) },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = homeInset, bottom = BarGap)
                    .graphicsLayer {
                        val lift = ownLift()
                        translationY = -band(pullValue()) - lift
                        val fadeSpan = (keyboardHeight - navBarHeight).coerceAtLeast(0f) * CARDS_FADE_IN
                        val fade = if (lift <= 0f || fadeSpan <= 0f) 1f else ((fadeSpan - lift) / fadeSpan).coerceIn(0f, 1f)
                        val shown = cardsVisible.value * fade
                        alpha = shown
                        val scale = 0.6f + 0.4f * shown
                        scaleX = scale
                        scaleY = scale
                    },
            )
        }
    }

    fun dontOpen() {
        if (pausing == null) return
        scope.launch {
            pauseVeil.animateTo(0f, tween(PAUSE_FADE_MS, easing = Emphasized))
            pausing = null
        }
    }
    BackHandler(enabled = pausing != null) { dontOpen() }

    pausing?.let { request ->
        val pkg = request.app.component.packageName
        PauseScreen(
            veil = { pauseVeil.value },
            app = request.app,
            // Null without usage access: then the screen just doesn't say.
            usage = appTimes?.let { times ->
                val opens = appOpens?.get(pkg) ?: 0
                val ms = times[pkg] ?: 0L
                if (opens == 0) {
                    stringResource(R.string.pause_not_opened)
                } else if (ms < 60_000) {
                    // "0m today" says nothing: under a minute, only how often.
                    pluralStringResource(R.plurals.pause_opened_today, opens, opens)
                } else {
                    // "Opened 14 times today · 12m"
                    stringResource(
                        R.string.pause_usage,
                        pluralStringResource(R.plurals.pause_opened_today, opens, opens),
                        formatDuration(ms),
                    )
                }
            },
            onDontOpen = ::dontOpen,
            onOpen = request.go,
        )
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

    // The weekly check-in, on the plain home screen only.
    weekly?.let { list ->
        if (!searchOpen && pausing == null && !forecastOpen) {
            WeeklyCheckIn(list, vm::cachedIcon, vm::icon) { picked -> vm.finishWeekly(picked) }
        }
    }

    val forecast = weather
    if (forecastOpen && forecast != null) {
        ModalBottomSheet(onDismissRequest = { forecastOpen = false }) {
            ForecastSheet(forecast)
        }
    }
}

@Composable
internal fun weatherIcon(weather: Weather?): Int =
    if (weather == null) R.drawable.ic_w_cloud else weatherIcon(weather.code, weather.isDay)

/** Material weather icon for a WMO weather code (as Open-Meteo reports it). */
fun weatherIcon(code: Int, isDay: Boolean): Int = when (code) {
    0, 1 -> if (isDay) R.drawable.ic_w_clear_day else R.drawable.ic_w_clear_night
    2 -> if (isDay) R.drawable.ic_w_partly_day else R.drawable.ic_w_partly_night
    3 -> R.drawable.ic_w_cloud
    45, 48 -> R.drawable.ic_w_fog
    51, 53, 55 -> R.drawable.ic_w_drizzle
    61, 63, 80, 81 -> R.drawable.ic_w_rain
    65, 82 -> R.drawable.ic_w_heavy_rain
    56, 57, 66, 67 -> R.drawable.ic_w_sleet
    in 71..77, 85, 86 -> R.drawable.ic_w_snow
    in 95..99 -> R.drawable.ic_w_storm
    else -> R.drawable.ic_w_cloud
}

/** The home screen's two cards: weather (narrower) and today's screen time, as wide as the bar. */
@Composable
private fun BentoCards(
    showWeather: Boolean,
    showScreenTime: Boolean,
    weather: Weather?,
    hasLocationPermission: Boolean,
    screenTime: Long?,
    enabled: Boolean,
    onWeather: () -> Unit,
    onScreenTime: () -> Unit,
    modifier: Modifier,
    /** 0 = hidden (search open), 1 = shown. */
    visible: () -> Float,
) {
    val locale = Locale.getDefault()
    fun Modifier.popIn(@Suppress("UNUSED_PARAMETER") i: Int) = graphicsLayer { alpha = visible() }
    BoxWithConstraints(modifier.fillMaxWidth()) {
    val cards = maxWidth - CardGap
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CardGap)) {
        if (showWeather) BentoCard(
            value = weather?.let { "${it.temperature}${it.unit}" } ?: "–",
            label = when {
                weather != null -> weatherText(weather.code, weather.isDay)?.let { stringResource(it) }.orEmpty()
                !hasLocationPermission -> stringResource(R.string.weather_tap)
                else -> stringResource(R.string.weather_loading)
            },
            icon = weatherIcon(weather),
            enabled = enabled,
            onClick = onWeather,
            // As wide as its label needs ("Partly cloudy"), never narrower than its share and
            // never squeezing screen time below its own.
            modifier = (if (showScreenTime) Modifier
                .widthIn(min = cards * WEATHER_SHARE, max = maxOf(cards * WEATHER_SHARE, cards - ScreenTimeMinWidth))
                else Modifier.weight(1f))
                .popIn(0),
        )
        if (showScreenTime) BentoCard(
            value = screenTime?.let { formatDuration(it) } ?: "–",
            label = stringResource(if (screenTime != null) R.string.screen_time_card else R.string.screen_time_allow),
            icon = R.drawable.ic_hourglass,
            enabled = enabled,
            onClick = onScreenTime,
            modifier = Modifier.weight(1f).popIn(1),
        )
    }
    }
}

@Composable
private fun BentoCard(value: String, label: String, icon: Int, enabled: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    // A plain box rather than a Surface: hidden while searching, it must not catch any touch.
    Box(
        modifier
            .height(CardHeight)
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainerHigh)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Column(
            // A little more room below: the big value on top already carries extra line height.
            Modifier.fillMaxHeight().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            Text(
                value,
                color = colors.onSurface,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 32.sp),
                maxLines = 1,
            )
            // The icon leads the label, at the label's size and weight (Material Symbols, weight 400).
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(painterResource(icon), contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(18.dp))
                // Same weight and letter spacing as the search bar's text (bodyLarge), at label size.
                Text(
                    label,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize, lineHeight = 20.sp),
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The forecast, in a Material bottom sheet: now, the next hours and the next days. */
@Composable
private fun ForecastSheet(weather: Weather) {
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    val locale = Locale.getDefault()
    val today = weather.days.firstOrNull()
    Column(
        Modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f)) {
                weather.place?.let { Text(it, style = type.titleSmall, color = colors.onSurfaceVariant) }
                Text("${weather.temperature}${weather.unit}", style = type.displayMedium)
                Text(
                    listOfNotNull(
                        weatherText(weather.code, weather.isDay)?.let { stringResource(it) }.orEmpty(),
                        today?.let { "H ${it.high}°  L ${it.low}°" },
                    ).joinToString("  ·  "),
                    style = type.bodyLarge,
                    color = colors.onSurfaceVariant,
                )
            }
            Icon(painterResource(weatherIcon(weather)), contentDescription = null, tint = colors.primary, modifier = Modifier.size(56.dp))
        }
        if (weather.hours.isNotEmpty()) {
            Row(
                Modifier
                    .padding(top = 24.dp, bottom = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(colors.surfaceContainerHigh)
                    .padding(vertical = 16.dp, horizontal = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                weather.hours.forEach { hour ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(hour.label, style = type.labelMedium, color = colors.onSurfaceVariant)
                        Spacer(Modifier.height(6.dp))
                        Icon(painterResource(weatherIcon(hour.code, hour.isDay)), contentDescription = null, tint = colors.primary, modifier = Modifier.size(24.dp))
                        Spacer(Modifier.height(6.dp))
                        Text("${hour.temperature}°", style = type.titleMedium)
                    }
                }
            }
        }
        weather.days.forEach { day ->
            Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(day.label, style = type.bodyLarge, modifier = Modifier.weight(1f))
                Icon(painterResource(weatherIcon(day.code, true)), contentDescription = null, tint = colors.primary, modifier = Modifier.padding(end = 12.dp).size(24.dp))
                Text(weatherText(day.code, true)?.let { stringResource(it) }.orEmpty(), style = type.bodyLarge, color = colors.onSurfaceVariant, modifier = Modifier.width(112.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${day.high}° / ${day.low}°", style = type.bodyLarge, textAlign = TextAlign.End, modifier = Modifier.width(80.dp))
            }
        }
        Text(
            stringResource(R.string.weather_credit),
            style = type.labelSmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

@Composable
private fun SearchContent(
    open: Boolean,
    listHeight: Dp,
    imeShowing: Boolean,
    listAlpha: () -> Float,
    /** Read during layout only: it changes every frame while opening and closing. */
    barInset: () -> Dp,
    /** Extra room at the bar's end, for the favourite's bubble on the home screen (read during layout). */
    barEndExtra: () -> Dp = { 0.dp },
    onFieldFocused: (Boolean) -> Unit,
    /** Bumped by every request to open (or reopen) the search: the field takes focus and the keyboard comes up. */
    openSignal: Int,
    /** A tap on the bar, whatever the field's focus. */
    onBarTap: () -> Unit,
    /** The back key, before the keyboard sees it. True if it was handled. */
    onBackBeforeKeyboard: () -> Boolean,
    sheetModifier: Modifier,
    query: String,
    results: List<AppEntry>,
    /** Today's time in each app (ms, by package; null without usage access); the top match shows its own at the row's end. */
    appTimes: Map<String, Long>?,
    appOpens: Map<String, Int>?,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    onQueryChange: (String) -> Unit,
    onLaunch: (AppEntry) -> Unit,
    appMenu: AppMenu,
    engine: SearchEngine?,
    onSearchWeb: () -> Unit,
    /** Whether the query asks for the settings: a row for them shows after the apps. */
    settingsRow: Boolean,
    onOpenSettings: () -> Unit,
    /** The text of a suggestion to pause the top match, or null. */
    suggestion: String?,
    /** Shown in the suggestion's place for a moment once it is answered. */
    suggestNote: String?,
    onSuggestAccept: () -> Unit,
    onSuggestDecline: () -> Unit,
    /** Called with the swipe's downward speed in dp/ms, or null for a tap or key. */
    onDismiss: (Float?) -> Unit,
) {
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val imeShowingNow by rememberUpdatedState(imeShowing)
    val openNow by rememberUpdatedState(open)
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(openSignal) {
        if (openSignal == 0) return@LaunchedEffect
        // Focusing the field brings the keyboard up by itself. But the field may still hold its
        // focus from a moment ago (reopening while it was closing): then only asking for the
        // keyboard brings it back, and asking reverses a keyboard that is on its way down.
        if (hasFocus) keyboard?.show() else focus.requestFocus()
        // A request the system dropped: ask once more, without touching the focus (dropping and
        // retaking it made the keyboard jump between layouts).
        delay(500)
        if (openNow && !imeShowingNow) keyboard?.show()
    }
    // Let go of the field only once the keyboard is fully gone (dropping it earlier made the
    // keyboard jump), so the next tap on the bar opens the search again.
    // Not at the very moment the keyboard is gone, though: after a swipe-down close, dropping
    // focus right then made the keyboard pop back up a sliver and go down again.
    LaunchedEffect(open, imeShowing) {
        if (!open && !imeShowing) {
            delay(400)
            focusManager.clearFocus()
        }
    }
    val density = LocalDensity.current
    val dismissDistance = with(density) { 56.dp.toPx() }
    val view = LocalView.current
    val hasResults = query.isNotBlank()
    val colors = MaterialTheme.colorScheme

    Box(
        Modifier
            .fillMaxSize()
            // Swipe down closes the search, at the swipe's speed, with a haptic tick, but only
            // while no results show (with results, a swipe down belongs to the list). Taps
            // still reach the results.
            .pointerInput(open, hasResults) {
                if (!open || hasResults) return@pointerInput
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
                        view.performHapticFeedback(
                            if (Build.VERSION.SDK_INT >= 34) HapticFeedbackConstants.GESTURE_THRESHOLD_ACTIVATE
                            else HapticFeedbackConstants.CONTEXT_CLICK,
                        )
                        onDismiss(velocity.calculateVelocity().y / density.density / 1000f)
                    }
                }
            },
    ) {
        // Tapping anywhere above the results dismisses the search.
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

        // The results and search bar ride up with the keyboard. Fixed height (4.5 rows), so
        // nothing above moves while you type.
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(sheetModifier),
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(listHeight + BarBlock),
            ) {
                // Best match at the bottom, right above the search bar. Rows that don't fit fold
                // into a stack of icons at the top; dragging down brings them out one by one. The
                // rows run down behind the bar.
                // A suggestion card sits right above the bar; the rows make room for it.
                val cardShown = open && (suggestion != null || suggestNote != null)
                var cardHeight by remember { mutableStateOf(0.dp) }
                val cardSpace by animateDpAsState(
                    if (cardShown) cardHeight + 8.dp else 0.dp,
                    tween(320, easing = Emphasized),
                    label = "card",
                )
                StackedResults(
                    open = open,
                    query = query,
                    results = results,
                    appTimes = appTimes,
                    appOpens = appOpens,
                    engine = engine,
                    settingsRow = settingsRow,
                    onOpenSettings = onOpenSettings,
                    rowsBottom = (listHeight - cardSpace).coerceAtLeast(RowHeight + StackHeight),
                    cachedIcon = cachedIcon,
                    loadIcon = loadIcon,
                    onLaunch = onLaunch,
                    appMenu = appMenu,
                    onSearchWeb = onSearchWeb,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(listHeight + BarBlock - BarGap)
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            alpha = listAlpha()
                        }
                        .drawWithContent {
                            drawContent()
                            // Nothing may show around the bar's rounded ends: cut out the pill
                            // itself and everything below its middle line.
                            val barH = BarHeight.toPx()
                            val inset = OpenInset.toPx()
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
                )
                // What the card last showed: while it fades out, it keeps showing that (the note
                // clearing would otherwise bring the buttons back for the length of the fade).
                var cardText by remember { mutableStateOf("") }
                var cardAnswered by remember { mutableStateOf(false) }
                if (cardShown) {
                    cardText = suggestNote ?: suggestion.orEmpty()
                    cardAnswered = suggestNote != null
                }
                androidx.compose.animation.AnimatedVisibility(
                    visible = cardShown,
                    enter = fadeIn(tween(240, 80)) + slideInVertically(tween(320, easing = Emphasized)) { it / 3 },
                    exit = fadeOut(tween(160)),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = OpenInset, end = OpenInset, bottom = BarBlock)
                        .onSizeChanged { with(density) { if (it.height > 0) cardHeight = it.height.toDp() } },
                ) {
                    SuggestionCard(
                        text = cardText,
                        answered = cardAnswered,
                        onAccept = onSuggestAccept,
                        onDecline = onSuggestDecline,
                    )
                }
                SearchField(
                    query = query,
                    onQueryChange = onQueryChange,
                    acceptsInput = open,
                    onGo = {
                        val top = results.firstOrNull()
                        when {
                            top != null -> onLaunch(top)
                            settingsRow -> onOpenSettings()
                            query.isNotBlank() -> onSearchWeb()
                        }
                    },
                    focusRequester = focus,
                    onFocused = { hasFocus = it; onFieldFocused(it) },
                    onTap = onBarTap,
                    onBackBeforeKeyboard = onBackBeforeKeyboard,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        // The side insets are applied in layout, so their animation re-measures the
                        // bar without recomposing it.
                        .layout { measurable, constraints ->
                            val start = barInset().roundToPx()
                            val end = start + barEndExtra().roundToPx()
                            val placeable = measurable.measure(constraints.offset(horizontal = -(start + end)))
                            layout(constraints.constrainWidth(placeable.width + start + end), placeable.height) {
                                placeable.place(start, 0)
                            }
                        }
                        .padding(bottom = BarGap),
                )
            }
            // The larger of navigation bar and keyboard, never both (stacking them overshot).
            // Above the navigation bar; the lift above the keyboard is a translation (see sheetModifier).
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

/**
 * The results, best match at the bottom. Rows above the visible ones fold into a stack of their
 * icons at the top, with "N more" beside it. Dragging down moves rows out of the stack one by
 * one: the stacked icons slide right, the front one grows into a full row and the next one slides
 * in from the left. With a single folded row left, it shows small with its name instead of
 * "1 more", and grows into place. Flings carry on and settle on a row. Tapping the stack, or a
 * folded row, unfolds everything.
 */
@Composable
private fun StackedResults(
    open: Boolean,
    query: String,
    results: List<AppEntry>,
    appTimes: Map<String, Long>?,
    appOpens: Map<String, Int>?,
    engine: SearchEngine?,
    settingsRow: Boolean,
    onOpenSettings: () -> Unit,
    rowsBottom: Dp,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    onLaunch: (AppEntry) -> Unit,
    appMenu: AppMenu,
    onSearchWeb: () -> Unit,
    modifier: Modifier,
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    // The app whose long-press menu is open (by key), with its shortcuts, loaded before it opens.
    var menuFor by remember { mutableStateOf<Pair<String, List<AppShortcut>>?>(null) }
    // The keyboard is out of the menu's reach: typing (or the search closing) closes the menu.
    LaunchedEffect(query, open) { menuFor = null }
    val colors = MaterialTheme.colorScheme
    val showWeb = query.isNotBlank()
    // Rows: the apps first, then the settings row (when asked for), then the web search.
    val count = results.size + (if (settingsRow) 1 else 0) + if (showWeb) 1 else 0

    val rowPx = with(density) { RowHeight.toPx() }
    val stackPx = with(density) { StackHeight.toPx() }
    val rowsBottomPx = with(density) { rowsBottom.toPx() }
    val visibleRows = ((rowsBottom - StackHeight) / RowHeight).toInt().coerceAtLeast(1)
    val maxScroll = maxOf(0f, (count - visibleRows) * rowPx)

    // How far the rows have been pulled down (px), 0 = everything that doesn't fit is folded.
    var scroll by remember { mutableFloatStateOf(0f) }
    val currentMax by rememberUpdatedState(maxScroll)
    val currentCount by rememberUpdatedState(count)
    fun s() = scroll.coerceIn(0f, currentMax)

    /** How far row [i] is beyond the stack's edge, in rows: < 0 out (a row), >= 0 folded. */
    fun depth(i: Int): Float {
        val slotTop = rowsBottomPx - rowPx * (i + 1) + s()
        return ((stackPx - rowPx) - slotTop) / rowPx
    }
    /** 1 = a full row, 0 = folded into the stack. */
    fun unfolded(i: Int) = (-depth(i)).coerceIn(0f, 1f)
    fun foldedCount() = (0 until currentCount).count { unfolded(it) < 1f }
    /** 1 when the last row is the only folded one left (shows its name instead of "1 more"). */
    fun solo(): Float {
        val n = currentCount
        if (n < 2 || unfolded(n - 1) >= 1f) return 0f
        return unfolded(n - 2)
    }
    val folded by remember { derivedStateOf { foldedCount() } }

    val decay = rememberSplineBasedDecay<Float>()
    // A real scrollable (not a bare drag), so the rows know they are in a scrolling container:
    // touching a row only shows its pressed state if the finger doesn't start scrolling, so a
    // quick swipe no longer drags a pressed highlight along with the rows.
    val scrollState = rememberScrollableState { delta ->
        val before = s()
        scroll = (before + delta).coerceIn(0f, currentMax)
        scroll - before
    }
    LaunchedEffect(query) {
        scrollState.stopScroll()
        scroll = 0f
    }
    /** After a release or fling: carry on with the finger's speed, then settle exactly on a row. */
    val flingBehavior = remember(decay) {
        object : FlingBehavior {
            override suspend fun ScrollScope.performFling(initialVelocity: Float): Float {
                var last = s()
                AnimationState(s(), initialVelocity).animateDecay(decay) {
                    scrollBy(value - last)
                    last = value
                    if (value < 0f || value > currentMax) cancelAnimation()
                }
                val target = (Math.round(s() / rowPx) * rowPx).coerceIn(0f, currentMax)
                var prev = s()
                animate(prev, target, animationSpec = tween(200, easing = Emphasized)) { v, _ ->
                    scrollBy(v - prev)
                    prev = v
                }
                return 0f
            }
        }
    }
    fun unfoldAll() {
        scope.launch {
            scrollState.scroll {
                var prev = s()
                animate(prev, currentMax, animationSpec = tween(320, easing = Emphasized)) { v, _ ->
                    scrollBy(v - prev)
                    prev = v
                }
            }
        }
    }

    Box(
        modifier.scrollable(
            state = scrollState,
            orientation = Orientation.Vertical,
            // Only when something is folded: otherwise the swipe down closes the search.
            enabled = open && maxScroll > 0f,
            flingBehavior = flingBehavior,
        ),
    ) {
        for (i in 0 until count) {
            val app = results.getOrNull(i)
            val isSettings = app == null && settingsRow && i == results.size
            val isWeb = app == null && !isSettings
            key(app?.key ?: if (isSettings) "settings" else "web") {
                StackRow(
                    label = when {
                        app != null -> app.label
                        isSettings -> stringResource(R.string.settings_row)
                        else -> stringResource(
                            R.string.search_web,
                            engine?.label ?: stringResource(R.string.the_web),
                            query.trim(),
                        )
                    },
                    // Only on the highlighted top match (the one Enter opens), and only with usage
                    // access. Under a minute shows how often it was opened ("0m" would read oddly).
                    time = if (app == null || i != 0 || appTimes == null) null else {
                        val pkg = app.component.packageName
                        val opens = appOpens?.get(pkg) ?: 0
                        appTimes[pkg]?.takeIf { it >= 60_000 }?.let { formatDuration(it) }
                            ?: if (opens > 0) pluralStringResource(R.plurals.pause_opened_today, opens, opens)
                            else stringResource(R.string.not_used_today)
                    },
                    // The top match is highlighted (Enter opens it); the web row only when no app matches.
                    isDefault = i == 0,
                    unfolded = { unfolded(i) },
                    depth = { depth(i) },
                    solo = { if (i == currentCount - 1) solo() else 0f },
                    top = {
                        val t = unfolded(i)
                        // Folded: the row sits so its (scaled) icon is at its place in the pile.
                        val stackTop = with(density) {
                            (pileCentre(depth(i).coerceIn(0f, STACK_ICONS.toFloat())) - 28.dp).toPx()
                        }
                        val rowTop = rowsBottomPx - rowPx * (i + 1) + s() + with(density) { 2.dp.toPx() }
                        stackTop + (rowTop - stackTop) * t
                    },
                    onClick = {
                        when {
                            unfolded(i) < 1f -> unfoldAll()
                            app != null -> onLaunch(app)
                            isSettings -> onOpenSettings()
                            else -> onSearchWeb()
                        }
                    },
                    onLongClick = {
                        if (app != null && unfolded(i) >= 1f) {
                            scope.launch { menuFor = app.key to appMenu.shortcuts(app) }
                        }
                    },
                    modifier = Modifier.zIndex((count - i).toFloat()),
                ) {
                    if (app != null) {
                        val iconPx = with(density) { IconSize.roundToPx() }
                        val icon by produceState(cachedIcon(app), app.iconKey) {
                            value = cachedIcon(app) ?: loadIcon(app, iconPx)
                        }
                        icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(IconSize)) }
                        val open = menuFor?.takeIf { it.first == app.key }
                        AppMenuPopup(
                            app = app,
                            shortcuts = open?.second.orEmpty(),
                            expanded = open != null,
                            menu = appMenu,
                            onDismiss = { menuFor = null },
                        )
                    } else if (isSettings) {
                        // The app's own flower, on its own background colour.
                        Box(
                            Modifier
                                .size(IconSize)
                                .background(colorResource(R.color.brand_background), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Image(painterResource(R.drawable.ic_launcher_flower), contentDescription = null, modifier = Modifier.size(IconSize * 1.6f))
                        }
                    } else {
                        Box(
                            Modifier
                                .size(IconSize)
                                .background(colors.surfaceContainerHigh, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(R.drawable.ic_web), contentDescription = null, tint = colors.onSurface)
                        }
                    }
                }
            }
        }
        // "7 more", right of the stacked icons; it gives way to the last row's own name.
        Text(
            stringResource(R.string.more_results, folded),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
            color = colors.onSurfaceVariant,
            modifier = Modifier
                .zIndex(count + 1f)
                .height(StackHeight)
                .wrapContentHeight(Alignment.CenterVertically)
                .graphicsLayer {
                    alpha = if (folded > 0) (1f - solo() * 2f).coerceIn(0f, 1f) else 0f
                    translationX = (OpenInset + IconInset + IconSize + 12.dp).toPx()
                },
        )
    }
}

/**
 * A result row that can fold into the stack. [unfolded] runs from 0 (only its icon shows, small,
 * in the stack) to 1 (a full row at [top]); [depth] is its place in the stack (0 = front, at the
 * right; the next ones to the left). [solo] is 1 for the last folded row once it is alone: it
 * then shows small with its name.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StackRow(
    label: String,
    /** Today's time in the app, at the row's right end; null for none. */
    time: String?,
    isDefault: Boolean,
    unfolded: () -> Float,
    depth: () -> Float,
    solo: () -> Float,
    top: () -> Float,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier,
    icon: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier
            .graphicsLayer {
                val t = unfolded()
                val alone = solo()
                translationY = top()
                // In the pile: the front icon at the bottom, smaller ones peeking out above it; one
                // more fades in at the back as the front one leaves. Further ones are not drawn.
                val d = depth()
                alpha = when {
                    t > 0f || alone > 0f -> 1f
                    d < STACK_ICONS - 1 -> 1f
                    else -> (STACK_ICONS - d).coerceIn(0f, 1f)
                }
            }
            .padding(horizontal = OpenInset, vertical = 0.dp)
            .fillMaxWidth()
            .height(IconSize + IconInset * 2)
            .clip(CircleShape)
            .drawBehind {
                if (isDefault) drawRect(colors.secondaryContainer, alpha = unfolded())
            }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = IconInset, end = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(IconSize)
                .graphicsLayer {
                    // Folded: smaller the further back it is, centred on the icon column (so the
                    // front one grows straight into its row). The last one on its own stays in
                    // the pile too; only its name shows.
                    val t = unfolded()
                    val folded = pileSize(depth().coerceIn(0f, STACK_ICONS.toFloat())) / IconSize
                    val scale = folded + (1f - folded) * t
                    scaleX = scale
                    scaleY = scale
                }
                .drawBehind {
                    // A ring in the background colour separates the stacked icons. It stays the
                    // same throughout (on the highlighted row, in the highlight's colour).
                    val ring = if (isDefault) lerp(colors.surface, colors.secondaryContainer, unfolded()) else colors.surface
                    drawCircle(ring, radius = size.minDimension / 2f + 3.dp.toPx())
                },
        ) { icon() }
        Spacer(Modifier.width(16.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (isDefault) colors.onSecondaryContainer else colors.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            // The name comes in late, once the row is nearly out of the stack (so it never runs
            // into "N more"), or straight away for the last row on its own.
            modifier = Modifier
                .weight(1f)
                .graphicsLayer {
                    val late = ((unfolded() - 0.6f) / 0.4f).coerceIn(0f, 1f)
                    alpha = maxOf(late * late, solo())
                },
        )
        if (time != null) {
            Spacer(Modifier.width(12.dp))
            // Only on a full row, not on the last folded one showing small with its name.
            Text(
                time,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize),
                color = if (isDefault) colors.onSecondaryContainer.copy(alpha = 0.7f) else colors.onSurfaceVariant,
                maxLines = 1,
                // 22dp to the row's end in all (with its 16dp): about the space above and below
                // the digits in the 56dp row, so the time sits evenly in the pill's round end.
                modifier = Modifier
                    .padding(end = 6.dp)
                    .graphicsLayer {
                        val late = ((unfolded() - 0.6f) / 0.4f).coerceIn(0f, 1f)
                        alpha = late * late
                    },
            )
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
    val icon by produceState(cachedIcon(app), app.iconKey) {
        value = cachedIcon(app) ?: loadIcon(app, iconPx)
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

private val BubbleSize = 56.dp

/** The themed symbol is drawn as a whole adaptive icon this size, so the symbol itself is ~26dp. */
private val FavouriteGlyphSize = 46.dp

/** The favourite app's bubble on the home screen: its icon in a circle the bar's colour. */
@Composable
private fun FavouriteBubble(
    app: AppEntry,
    cachedIcon: (AppEntry) -> FavouriteIcon?,
    loadIcon: suspend (AppEntry, Int, Int) -> FavouriteIcon?,
    /** The same long-press menu as the app's row in the search. */
    menu: AppMenu,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val scope = rememberCoroutineScope()
    var shortcuts by remember { mutableStateOf<List<AppShortcut>?>(null) }
    // Hidden (the search opened): no menu hanging in the air.
    LaunchedEffect(enabled) { if (!enabled) shortcuts = null }
    val density = LocalDensity.current
    val iconPx = with(density) { 40.dp.roundToPx() }
    val glyphPx = with(density) { FavouriteGlyphSize.roundToPx() }
    val icon by produceState(cachedIcon(app), app.iconKey) { value = cachedIcon(app) ?: loadIcon(app, glyphPx, iconPx) }
    val colors = SearchBarDefaults.colors()
    // A plain box rather than a Surface: hidden while searching, it must not catch any touch
    // (it rides up beside the open bar). Only clickable while shown.
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(BubbleSize)
            .clip(CircleShape)
            .background(colors.containerColor)
            .then(
                if (enabled) {
                    Modifier.combinedClickable(
                        onClickLabel = stringResource(R.string.favourite_open, app.label),
                        onClick = onClick,
                        onLongClick = { scope.launch { shortcuts = menu.shortcuts(app) } },
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        icon?.let {
            if (it.glyph) {
                // Only the symbol, in the search bar's icon colour: no second disc inside the bubble.
                Image(
                    it.bitmap,
                    contentDescription = app.label,
                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.size(FavouriteGlyphSize),
                )
            } else {
                Image(it.bitmap, contentDescription = app.label, modifier = Modifier.size(40.dp))
            }
        }
        AppMenuPopup(
            app = app,
            shortcuts = shortcuts.orEmpty(),
            expanded = shortcuts != null,
            menu = menu,
            onDismiss = { shortcuts = null },
        )
    }
}

/** What an app's long-press menu can do. */
class AppMenu(
    val shortcuts: suspend (AppEntry) -> List<AppShortcut>,
    val shortcutIcon: suspend (AppShortcut, Int) -> ImageBitmap?,
    val onShortcut: (AppEntry, AppShortcut) -> Unit,
    val onAppInfo: (AppEntry) -> Unit,
    val canUninstall: (AppEntry) -> Boolean,
    val onUninstall: (AppEntry) -> Unit,
    val isPaused: (AppEntry) -> Boolean,
    val onTogglePause: (AppEntry) -> Unit,
    val isFavourite: (AppEntry) -> Boolean,
    val onToggleFavourite: (AppEntry) -> Unit,
)

/** An app waiting on the pause screen, and what opens it once the user still wants it. */
private class PauseRequest(val app: AppEntry, val go: () -> Unit)

/** A moment to read the question before the breath starts. */
private const val LEAD_MS = 1_200
/** One slow breath, half in and half out. */
private const val BREATH_MS = 12_000
/** How long the pause lasts: a little longer than one sec's 10 seconds, so the breath isn't rushed. */
private const val PAUSE_MS = LEAD_MS + BREATH_MS
/** The Open button fades from greyed out to its full colour over the pause's last stretch. */
private const val OPEN_FADE_MS = 500f
private val ButtonHeight = 56.dp
private val FlowerSize = 216.dp
/** The flower and its words fade in and out over this long. */
private const val BREATH_FADE_MS = 600f
/** The petals' smallest size, as a share of their full size: they fade rather than shrink away. */
private const val PETAL_MIN_SCALE = 0.45f
/** How long the pause screen takes to fade in over the search (and out to home). */
private const val PAUSE_FADE_MS = 250
/** How long the pause takes to cover the search: quick, while the keyboard is on its way down. */
private const val PAUSE_FADE_IN_MS = 150
/** The buttons fade in over this last share of the keyboard's way down. */
private const val BUTTONS_FADE_SPAN = 0.4f

/**
 * The pause before opening an app the user marked: one slow breath, today's use of the app,
 * and a way out. "Don't open" is the main action throughout; opening waits for the countdown.
 * Back (or a tap outside, there is none) counts as not opening.
 */
@Composable
private fun PauseScreen(
    veil: () -> Float,
    app: AppEntry,
    usage: String?,
    onDontOpen: () -> Unit,
    onOpen: () -> Unit,
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) { progress.animateTo(1f, tween(PAUSE_MS, easing = LinearEasing)) }
    val done = progress.value >= 1f
    val elapsedMs = progress.value * PAUSE_MS
    val colors = MaterialTheme.colorScheme
    val type = MaterialTheme.typography
    // A layer in the launcher's own window (not a dialog, whose window would pop in on top):
    // it fades in over the search, and nothing under it takes a touch.
    run {
        val edge = BarGap + with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }
        Surface(
            color = colors.surface,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = veil() }
                .pointerInput(Unit) {
                    // Being on top is what keeps touches from the launcher under it; the home
                    // screen's own gestures are off while it's up. Only the touch down is taken
                    // here: taking every move too made the buttons drop taps with the slightest
                    // wobble (a button's tap is cancelled when a move is taken).
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false).consume()
                    }
                },
        ) {
            // Laid out for the screen without the keyboard, so nothing moves while it slides away
            // (the search closes under this screen once it's up): the heading fades in, and the
            // buttons fade in as the keyboard's last stretch uncovers them.
            val density = LocalDensity.current
            val ime = WindowInsets.ime.getBottom(density)
            val buttonsBlock = with(density) { (ButtonHeight * 2 + 8.dp + edge).roundToPx() }
            // The buttons fade in over the keyboard's last stretch, so they arrive with it.
            val startIme = remember { ime }
            val buttonsAlpha = if (startIme <= 0) 1f else ((BUTTONS_FADE_SPAN - ime.toFloat() / startIme) / BUTTONS_FADE_SPAN).coerceIn(0f, 1f)
            Box(Modifier.fillMaxSize().windowInsetsPadding(SafeTop)) {
                // The space between the top of the screen and the buttons in thirds: the question
                // centred in the top one, the flower in the middle, the breathing words in the
                // bottom one.
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = edge, end = edge)
                        .padding(bottom = with(density) { buttonsBlock.toDp() }),
                ) {
                    // The app's name, at full strength throughout; how much it's been used today
                    // only appears once the breath is over, with the Open button. Its room is kept,
                    // so the name doesn't move when it comes.
                    val usageAlpha = ((elapsedMs - (PAUSE_MS - OPEN_FADE_MS)) / OPEN_FADE_MS).coerceIn(0f, 1f)
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                stringResource(R.string.pause_title, app.label),
                                style = type.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            if (usage != null) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    usage,
                                    style = type.bodySmall,
                                    color = colors.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.graphicsLayer { alpha = usageAlpha },
                                )
                            }
                        }
                    }
                    // After a moment to take it in, one slow breath, 6 s in and 6 s out, as one fluid
                    // motion: six soft petals in the theme's main colour (grey on a monochrome theme)
                    // grow and open into a flower, then close again, turning one way throughout.
                    // The flower fades in with "Breathe in" and out with "Breathe out", already
                    // moving; it never shrinks to a dot. The flower is the timer: no seconds.
                    val b = ((elapsedMs - LEAD_MS) / BREATH_MS).coerceIn(0f, 1f)
                    val breath = (1f - cos(2f * PI.toFloat() * b)) / 2f
                    val grow = PETAL_MIN_SCALE + (1f - PETAL_MIN_SCALE) * (1f - (1f - breath).pow(3))
                    val open = breath.pow(1.5f)
                    val spin = b * 2f * PI.toFloat() / 3f
                    fun fade(from: Float, to: Float) =
                        minOf((elapsedMs - from) / BREATH_FADE_MS, (to - elapsedMs) / BREATH_FADE_MS).coerceIn(0f, 1f)
                    val half = LEAD_MS + BREATH_MS / 2f
                    val flowerAlpha = fade(LEAD_MS.toFloat(), PAUSE_MS.toFloat())
                    val petal = colors.primary.copy(alpha = 0.2f * flowerAlpha)
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.size(FlowerSize)) {
                        // Petals overlap past the centre even fully open: no hole in the middle.
                        // Drawn for 168dp at full bloom, scaled to the flower's size.
                        val k = size.minDimension / 168.dp.toPx()
                        val distance = (40f * open).dp.toPx() * k
                        val radius = ((24f + 20f * open) * grow).dp.toPx() * k
                        repeat(6) { i ->
                            val angle = i * PI.toFloat() / 3f + spin
                            drawCircle(petal, radius, center + Offset(distance * cos(angle), distance * sin(angle)))
                        }
                    }
                    // The breath leads: the largest text on the screen.
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(R.string.pause_breathe_in),
                            // Medium weight, as in the mocks.
                            style = type.titleLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface,
                            modifier = Modifier.graphicsLayer { alpha = fade(LEAD_MS.toFloat(), half) },
                        )
                        Text(
                            stringResource(R.string.pause_breathe_out),
                            // Medium weight, as in the mocks.
                            style = type.titleLarge.copy(fontWeight = FontWeight.Medium),
                            color = colors.onSurface,
                            modifier = Modifier.graphicsLayer { alpha = fade(half, PAUSE_MS.toFloat()) },
                        )
                    }
                }
                // As on the home screen: the side margin is the gap from the buttons to the
                // bottom of the screen (navigation bar included), so they sit evenly in the corner.
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(start = edge, end = edge, bottom = edge)
                        .graphicsLayer { alpha = buttonsAlpha },
                ) {
                    Button(onClick = onDontOpen, modifier = Modifier.fillMaxWidth().height(ButtonHeight)) {
                        Text(stringResource(R.string.pause_dont_open), style = type.titleMedium)
                    }
                    Spacer(Modifier.height(8.dp))
                    // Always "Open"; it fades from greyed out to its full colour as the flower
                    // goes, rather than switching in one frame.
                    val tonal = ButtonDefaults.filledTonalButtonColors()
                    val ready = ((elapsedMs - (PAUSE_MS - OPEN_FADE_MS)) / OPEN_FADE_MS).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                    val container = lerp(tonal.disabledContainerColor.compositeOver(colors.surface), tonal.containerColor, ready)
                    val content = lerp(tonal.disabledContentColor.compositeOver(colors.surface), tonal.contentColor, ready)
                    FilledTonalButton(
                        onClick = onOpen,
                        enabled = done,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = container,
                            contentColor = content,
                            disabledContainerColor = container,
                            disabledContentColor = content,
                        ),
                        modifier = Modifier.fillMaxWidth().height(ButtonHeight),
                    ) {
                        Text(
                            stringResource(R.string.pause_open),
                            style = type.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/**
 * The long-press menu, as other launchers have it: the app's shortcuts in one group, then App
 * info and Uninstall (not for system apps) in another. Material 3's expressive menu, unstyled.
 * It opens at the row's icon.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun AppMenuPopup(
    app: AppEntry,
    shortcuts: List<AppShortcut>,
    expanded: Boolean,
    menu: AppMenu,
    onDismiss: () -> Unit,
) {
    val iconPx = with(LocalDensity.current) { ShortcutIconSize.roundToPx() }
    val canUninstall = menu.canUninstall(app)
    val groups = if (shortcuts.isEmpty()) 1 else 2
    // The menu can't take focus (see below), so on its own a tap outside it would also reach
    // whatever is under the finger: a row, the bar, the space that closes the search. A clear
    // layer over the whole screen, under the menu, takes such a tap and only closes the menu.
    if (expanded) {
        Popup(
            popupPositionProvider = WholeWindow,
            properties = PopupProperties(focusable = false, clippingEnabled = false),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false).consume()
                            onDismiss()
                            // The rest of the gesture (a drag, say) goes nowhere either.
                            while (true) {
                                val event = awaitPointerEvent()
                                event.changes.forEach { it.consume() }
                                if (event.changes.none { it.pressed }) break
                            }
                        }
                    },
            )
        }
    }
    DropdownMenuPopup(
        expanded = expanded,
        onDismissRequest = onDismiss,
        // Not focusable: taking the focus from the search field would drop the keyboard, and
        // with it the whole search. A tap outside still closes the menu.
        properties = PopupProperties(focusable = false),
    ) {
        if (shortcuts.isNotEmpty()) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(0, groups)) {
                shortcuts.forEachIndexed { i, shortcut ->
                    val icon by produceState<ImageBitmap?>(null, shortcut.key) { value = menu.shortcutIcon(shortcut, iconPx) }
                    DropdownMenuItem(
                        onClick = { onDismiss(); menu.onShortcut(app, shortcut) },
                        text = { Text(shortcut.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        shape = MenuDefaults.itemShape(i, shortcuts.size).shape,
                        leadingIcon = {
                            // Like the Pixel launcher: the whole icon, its disc included, a size up from
                            // the menu's own 24dp icons so its symbol reads.
                            Box(Modifier.size(ShortcutIconSize)) {
                                icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(ShortcutIconSize)) }
                            }
                        },
                    )
                }
            }
            Spacer(Modifier.height(MenuDefaults.GroupSpacing))
        }
        val actions = if (canUninstall) 4 else 3
        val paused = menu.isPaused(app)
        val favourite = menu.isFavourite(app)
        DropdownMenuGroup(shapes = MenuDefaults.groupShape(groups - 1, groups)) {
            DropdownMenuItem(
                onClick = { onDismiss(); menu.onTogglePause(app) },
                text = { Text(stringResource(R.string.pause_before_opening)) },
                shape = MenuDefaults.itemShape(0, actions).shape,
                leadingIcon = { Icon(painterResource(R.drawable.ic_hourglass), contentDescription = null, modifier = Modifier.size(24.dp)) },
                trailingContent = if (paused) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                } else {
                    null
                },
            )
            DropdownMenuItem(
                onClick = { onDismiss(); menu.onToggleFavourite(app) },
                text = { Text(stringResource(R.string.favourite_on_home)) },
                shape = MenuDefaults.itemShape(1, actions).shape,
                leadingIcon = { Icon(painterResource(R.drawable.ic_star), contentDescription = null, modifier = Modifier.size(24.dp)) },
                trailingContent = if (favourite) {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null) }
                } else {
                    null
                },
            )
            DropdownMenuItem(
                onClick = { onDismiss(); menu.onAppInfo(app) },
                text = { Text(stringResource(R.string.app_info)) },
                shape = MenuDefaults.itemShape(2, actions).shape,
                leadingIcon = { Icon(painterResource(R.drawable.ic_info), contentDescription = null) },
            )
            if (canUninstall) {
                DropdownMenuItem(
                    onClick = { onDismiss(); menu.onUninstall(app) },
                    text = { Text(stringResource(R.string.uninstall)) },
                    shape = MenuDefaults.itemShape(3, actions).shape,
                    leadingIcon = { Icon(painterResource(R.drawable.ic_delete), contentDescription = null) },
                )
            }
        }
    }
}

private val ShortcutIconSize = 32.dp
private val BarLetterSpacing = 0.25.sp

/** Puts a popup at the window's top left, whatever it's anchored to (for a full-screen layer). */
private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ) = IntOffset.Zero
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
) = OptionPicker(title, SearchEngine.entries, { it.label }, current, onPick, onDismiss)

/** Material 3 single-choice dialog. */
@Composable
internal fun <T> OptionPicker(
    title: String,
    options: List<T>,
    label: @Composable (T) -> String,
    selected: T?,
    onPick: (T) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.selectableGroup().verticalScroll(rememberScrollState())) {
                options.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(CircleShape)
                            .selectable(selected = option == selected, onClick = { onPick(option) }, role = Role.RadioButton),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Spacer(Modifier.width(8.dp))
                        Text(label(option), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) } },
    )
}

/**
 * The search bar: a text field drawn like Material 3's collapsed search bar (its surface, sizes
 * and colours).
 *
 * Not Material's SearchBar: its current version is a button that expands into Material's own
 * search screen and results (collapsed, it turns the keyboard off; its field expands on a tap and
 * drops focus on collapse), while ours types in place, under our own results.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
private fun SearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    /** False while the search is closed: keys tapped on a keyboard still sliding away go nowhere. */
    acceptsInput: Boolean,
    onGo: () -> Unit,
    focusRequester: FocusRequester,
    onFocused: (Boolean) -> Unit,
    onTap: () -> Unit,
    onBackBeforeKeyboard: () -> Boolean,
    modifier: Modifier = Modifier,
) {
    val slop = LocalViewConfiguration.current.touchSlop
    // Where the bar is on screen right now, to tell a tap from a drag by the finger's movement on
    // screen: the bar itself may be sliding under a finger that holds still.
    val barCoords = remember { arrayOfNulls<LayoutCoordinates>(1) }
    fun onScreen(p: Offset): Offset = barCoords[0]?.takeIf { it.isAttached }?.localToRoot(p) ?: p
    // The field keeps its own text; the model's query follows it, and it follows the model's
    // query when that changes on its own (cleared as the search closes). Only such a change is
    // copied back: a query that merely lags the typing (an older keystroke) must not undo the next.
    val text = rememberTextFieldState(query)
    val sent = remember { arrayOf(query) }
    val onQueryChangeNow by rememberUpdatedState(onQueryChange)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect {
            sent[0] = it
            onQueryChangeNow(it)
        }
    }
    LaunchedEffect(query) {
        if (query != sent[0] && query != text.text.toString()) text.setTextAndPlaceCursorAtEnd(query)
        sent[0] = query
    }
    val acceptsNow by rememberUpdatedState(acceptsInput)
    // Typing only: the clearing above is not input and goes through.
    val dropWhileClosed = remember { InputTransformation { if (!acceptsNow) revertAllChanges() } }
    val colors = SearchBarDefaults.colors()
    Surface(
        shape = SearchBarDefaults.inputFieldShape,
        color = colors.containerColor,
        contentColor = contentColorFor(colors.containerColor),
        tonalElevation = SearchBarDefaults.TonalElevation,
        shadowElevation = SearchBarDefaults.ShadowElevation,
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { barCoords[0] = it }
            // Every tap on the bar opens the search. Watched without consuming, before the field
            // handles it: a field that still holds its focus does nothing on a tap by itself.
            // A drag (the swipe up) is not a tap.
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val start = onScreen(down.position)
                    var moved = false
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if ((onScreen(change.position) - start).getDistance() > slop) moved = true
                        if (!change.pressed) {
                            if (!moved) onTap()
                            break
                        }
                    }
                }
            },
    ) {
        val scheme = MaterialTheme.colorScheme
        // bodyLarge, a little tighter: its 0.5sp looks looser at 16sp than on the cards' 14sp labels.
        val barText = MaterialTheme.typography.bodyLarge.copy(letterSpacing = BarLetterSpacing)
        BasicTextField(
            state = text,
            inputTransformation = dropWhileClosed,
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = barText.copy(color = scheme.onSurface),
            cursorBrush = SolidColor(scheme.primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { onGo() },
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(focusRequester)
                .onFocusChanged { onFocused(it.isFocused) }
                // Back reaches the keyboard first. A keyboard that is still coming up takes
                // it to cancel itself, and the search never heard of it (it stayed open
                // without a keyboard). So the search sees back first.
                .onInterceptKeyBeforeSoftKeyboard { e ->
                    e.key == Key.Back && onBackBeforeKeyboard()
                },
            decorator = { field ->
                // Material's search field layout: icon 16dp in, text 12dp after it, a 48dp clear
                // button 4dp from the end (16dp of room when there is none).
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.height(SearchBarDefaults.InputFieldHeight),
                ) {
                    Spacer(Modifier.width(16.dp))
                    Icon(painterResource(R.drawable.ic_search), contentDescription = null, tint = scheme.onSurface)
                    Spacer(Modifier.width(12.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (text.text.isEmpty()) {
                            Text(
                                stringResource(R.string.search_placeholder),
                                style = barText,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        field()
                    }
                    if (text.text.isNotEmpty()) {
                        IconButton(onClick = { text.clearText() }) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = stringResource(R.string.clear_search), tint = scheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(4.dp))
                    } else {
                        Spacer(Modifier.width(16.dp))
                    }
                }
            },
        )
    }
}

private val IconSize = 40.dp
private val IconInset = 8.dp

/** Whether [query] asks for the settings: the start of one of the comma-separated [keywords]. */
internal fun matchesSettings(query: String, keywords: String): Boolean {
    val q = normalize(query.trim())
    if (q.length < 2) return false
    // From 3 letters on, the start of a word; shorter only a whole word (e.g. 設定, 설정, 设置).
    return (keywords.split(',') + "settings" + "simple launcher").any {
        val k = normalize(it.trim())
        k.startsWith(q) && (q.length >= 3 || k == q)
    }
}

/** A suggestion to pause the top match, right above the search bar; once answered, a short note. */
@Composable
private fun SuggestionCard(text: String, answered: Boolean, onAccept: () -> Unit, onDecline: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(colors.surfaceContainerHigh)
            .padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = if (answered) 14.dp else 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SmallFlower(colors.primary, Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface, modifier = Modifier.weight(1f))
        }
        if (!answered) {
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onDecline) { Text(stringResource(R.string.suggest_not_now)) }
                Spacer(Modifier.width(4.dp))
                Button(onClick = onAccept) { Text(stringResource(R.string.suggest_add)) }
            }
        }
    }
}

/** The pause flower, small and still. */
@Composable
internal fun SmallFlower(color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val r = size.minDimension * 0.19f
        val d = size.minDimension * 0.17f
        repeat(6) { i ->
            val a = Math.toRadians(i * 60.0 - 90.0)
            drawCircle(color.copy(alpha = 0.28f), r, center + Offset((d * cos(a)).toFloat(), (d * sin(a)).toFloat()))
        }
    }
}

/** Once a week: the apps that took the most time, with a switch to add a pause to each. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun WeeklyCheckIn(
    apps: List<LauncherViewModel.WeekApp>,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    onDone: (Set<String>) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val on = remember(apps) { mutableStateMapOf<String, Boolean>().apply { apps.forEach { put(it.app.key, it.suggested) } } }
    val chosen = { on.filterValues { it }.keys }
    ModalBottomSheet(onDismissRequest = { onDone(emptySet()) }) {
        Column(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp).navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            SmallFlower(colors.primary, Modifier.size(56.dp))
            Spacer(Modifier.height(12.dp))
            Text(stringResource(R.string.weekly_title), style = MaterialTheme.typography.headlineSmall, color = colors.onSurface)
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.weekly_body),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            apps.forEach { item ->
                val iconPx = with(density) { IconSize.roundToPx() }
                val icon by produceState(cachedIcon(item.app), item.app.iconKey) { value = cachedIcon(item.app) ?: loadIcon(item.app, iconPx) }
                val checked = on[item.app.key] == true
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { on[item.app.key] = !checked }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(IconSize)) { icon?.let { Image(it, null, Modifier.size(IconSize)) } }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.app.label, style = MaterialTheme.typography.bodyLarge, color = colors.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            pluralStringResource(R.plurals.weekly_stat, item.opens, formatDuration(item.millis), item.opens),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.onSurfaceVariant,
                        )
                    }
                    Switch(checked = checked, onCheckedChange = { on[item.app.key] = it })
                }
            }
            Spacer(Modifier.height(16.dp))
            Button(onClick = { onDone(chosen()) }, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Text(stringResource(if (chosen().isEmpty()) R.string.weekly_keep else R.string.weekly_save))
            }
        }
    }
}
