package dev.simplelauncher

import android.content.Intent
import androidx.activity.BackEventCompat
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.SearchBar
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberSearchBarState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextAlign
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.produceState
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Simple Launcher's settings: a full page over the home screen, opened by typing "settings" in
 * the search or long-pressing the home screen.
 */
@Composable
fun SettingsPage(
    vm: LauncherViewModel,
    isHome: () -> Boolean,
    onSetHome: () -> Unit,
    onRequestLocation: () -> Unit,
    language: String,
    onLanguage: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    // Predictive back: the page shrinks and follows the swipe, and only goes when it's let go.
    val closeBack = predictiveBack(enabled = true, onBack = onBack)

    // Things that change outside the app (home app, usage access, location) are re-read on resume.
    var resumed by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        resumed++
        onPauseOrDispose { }
    }
    val home = remember(resumed) { isHome() }
    val hasUsage = remember(resumed) { vm.hasUsageAccess() }
    val hasLocation = remember(resumed) { vm.hasLocationPermission() }
    val blockerAvailable = remember { RecentsBlocker.isAvailable(context) }
    val blockerOn = remember(resumed) { RecentsBlocker.isEnabled(context) }

    val apps by vm.allApps.collectAsStateWithLifecycle()
    val paused by vm.pausedApps.collectAsStateWithLifecycle()
    val favourite by vm.favourite.collectAsStateWithLifecycle()
    val engine by vm.engine.collectAsStateWithLifecycle()
    val showWeather by vm.showWeather.collectAsStateWithLifecycle()
    val showScreenTime by vm.showScreenTime.collectAsStateWithLifecycle()
    val suggest by vm.suggestPauses.collectAsStateWithLifecycle()
    val weekly by vm.weeklyCheckIn.collectAsStateWithLifecycle()

    var dialog by remember { mutableStateOf<String?>(null) }
    // A subpage over the settings: "favourite" or "paused" (pick apps from a searchable list).
    var sub by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    val scroll = rememberScrollState()
    // Back from a subpage: it shrinks away over the settings (composed later, so it wins).
    var subBackCommitted by remember { mutableStateOf(false) }
    val subBack = predictiveBack(enabled = sub != null) { subBackCommitted = true; sub = null }
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    val pausedCount = apps.count { it.component.packageName in paused }

    // Every setting, by section. Searching filters these by title and description.
    val sections = listOf(
        stringResource(R.string.settings_section_home) to listOfNotNull(
            // Once Simple Launcher is the home app, there's nothing left to do here.
            if (!home) Entry(R.drawable.ic_home, stringResource(R.string.settings_home_app),
                stringResource(R.string.settings_home_app_off), onClick = onSetHome) else null,
            Entry(R.drawable.ic_star, stringResource(R.string.favourite_title),
                favourite?.label ?: stringResource(R.string.settings_favourite_none), onClick = { query = ""; sub = "favourite" }),
            Entry(R.drawable.ic_s_weather, stringResource(R.string.settings_weather), stringResource(R.string.settings_weather_sub),
                checked = showWeather, onClick = {
                    vm.setShowWeather(!showWeather)
                    if (!showWeather && !hasLocation) onRequestLocation()
                }),
            Entry(R.drawable.ic_hourglass, stringResource(R.string.settings_screen_time), stringResource(R.string.settings_screen_time_sub),
                checked = showScreenTime, onClick = {
                    vm.setShowScreenTime(!showScreenTime)
                    if (!showScreenTime && !hasUsage) vm.openUsageAccessSettings()
                }),
        ),
        stringResource(R.string.settings_section_mindful) to listOfNotNull(
            Entry(R.drawable.ic_s_paused, stringResource(R.string.settings_paused),
                if (pausedCount > 0) pluralStringResource(R.plurals.settings_paused_count, pausedCount, pausedCount)
                else stringResource(R.string.settings_paused_none), onClick = { query = ""; sub = "paused" }),
            Entry(R.drawable.ic_s_suggest, stringResource(R.string.settings_suggest), stringResource(R.string.settings_suggest_sub),
                checked = suggest, onClick = {
                    vm.setSuggestPauses(!suggest)
                    if (!suggest && !hasUsage) vm.openUsageAccessSettings()
                }),
            Entry(R.drawable.ic_s_weekly, stringResource(R.string.settings_weekly), stringResource(R.string.settings_weekly_sub),
                checked = weekly, onClick = {
                    vm.setWeeklyCheckIn(!weekly)
                    if (!weekly && !hasUsage) vm.openUsageAccessSettings()
                }),
            if (blockerAvailable) Entry(R.drawable.ic_s_block, stringResource(R.string.blocker_title),
                stringResource(if (blockerOn) R.string.blocker_on else R.string.blocker_off), onClick = {
                    runCatching {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }) else null,
        ),
        stringResource(R.string.settings_section_search) to listOf(
            Entry(R.drawable.ic_s_web, stringResource(R.string.settings_web_search),
                engine?.label ?: stringResource(R.string.not_set), onClick = { dialog = "engine" }),
        ),
        stringResource(R.string.settings_section_language) to listOf(
            Entry(R.drawable.ic_s_language, stringResource(R.string.settings_language), languageName(language),
                onClick = { dialog = "language" }),
        ),
        stringResource(R.string.settings_section_about) to listOf(
            Entry(R.drawable.ic_s_replay, stringResource(R.string.settings_intro), null, onClick = {
                onBack()
                vm.restartOnboarding()
            }),
            Entry(R.drawable.ic_s_info, stringResource(R.string.settings_version, version), null, onClick = null),
        ),
    )

    Box(
        Modifier
            .fillMaxSize()
            .predictiveBackTransform(closeBack)
            .background(colors.surfaceContainer)
            // The home screen underneath gets no taps.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        AnimatedContent(
            targetState = sub,
            transitionSpec = {
                val inward = targetState != null
                if (!inward && subBackCommitted) {
                    // The subpage already shrank and faded with the back swipe.
                    fadeIn() togetherWith ExitTransition.None
                } else {
                    (slideInHorizontally { w -> if (inward) w / 4 else -w / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { w -> if (inward) -w / 4 else w / 4 } + fadeOut())
                }
            },
            label = "settings page",
        ) { page ->
            LaunchedEffect(page) { if (page == null) { subBackCommitted = false; subBack.reset() } }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(if (page != null) colors.surfaceDim else Color.Transparent)
                    .then(if (page != null) Modifier.predictiveBackTransform(subBack) else Modifier)
                    .background(colors.surfaceContainer),
            ) {
            when (page) {
                "favourite" -> AppPickerPage(
                    title = stringResource(R.string.favourite_title),
                    // The current favourite first, like the paused ones.
                    apps = remember(apps) { apps.sortedByDescending { it.key == favourite?.key } },
                    cachedIcon = vm::cachedIcon,
                    loadIcon = vm::icon,
                    noneLabel = stringResource(R.string.settings_favourite_none),
                    selected = { it.key == favourite?.key },
                    multi = false,
                    onToggle = { app -> vm.setFavourite(app); sub = null },
                    onBack = { sub = null },
                )
                "paused" -> {
                    // Paused ones first (as they were on opening, so rows don't jump), then by name.
                    val ordered = remember(apps) { apps.sortedByDescending { it.component.packageName in paused } }
                    AppPickerPage(
                        title = stringResource(R.string.settings_paused),
                        apps = ordered,
                        cachedIcon = vm::cachedIcon,
                        loadIcon = vm::icon,
                        noneLabel = null,
                        selected = { it.component.packageName in paused },
                        multi = true,
                        onToggle = { app -> app?.let { vm.setPaused(it, it.component.packageName !in paused) } },
                        onBack = { sub = null },
                    )
                }
                else -> {
                    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
                    Column(Modifier.fillMaxSize().nestedScroll(bar.nestedScrollConnection)) {
                        // No back button: the settings are a place of their own; back (or home) leaves.
                        LargeFlexibleTopAppBar(
                            title = { Text(stringResource(R.string.settings_title)) },
                            actions = {
                                Image(
                                    painterResource(R.drawable.ic_launcher_flower), null,
                                    Modifier.padding(end = 12.dp).size(40.dp).clip(CircleShape),
                                )
                            },
                            windowInsets = WindowInsets.statusBarsIgnoringVisibility,
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = colors.surfaceContainer,
                                scrolledContainerColor = colors.surfaceContainer,
                            ),
                            scrollBehavior = bar,
                        )
                        Column(
                            Modifier
                                .fillMaxSize()
                                .verticalScroll(scroll)
                                .navigationBarsPadding()
                                .imePadding()
                                .padding(bottom = 32.dp),
                        ) {
                            Search(query, { query = it }, stringResource(R.string.settings_search))
                            Spacer(Modifier.height(8.dp))
                            val q = query.trim()
                            val shown = sections.map { (title, entries) ->
                                title to if (q.isEmpty()) entries else entries.filter { it.matches(q) }
                            }.filter { it.second.isNotEmpty() }
                            if (shown.isEmpty()) {
                                Text(
                                    stringResource(R.string.settings_no_results),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = colors.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                                    textAlign = TextAlign.Center,
                                )
                            }
                            for ((title, entries) in shown) {
                                Text(
                                    title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.primary,
                                    modifier = Modifier.padding(start = 32.dp, top = 16.dp, bottom = 8.dp),
                                )
                                Column(
                                    Modifier.padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
                                ) {
                                    entries.forEachIndexed { i, e -> EntryRow(e, i, entries.size) }
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }

    when (dialog) {
        "engine" -> OptionPicker(
            title = stringResource(R.string.engine_title),
            options = SearchEngine.entries,
            label = { it.label },
            selected = engine,
            onPick = { vm.setEngine(it); dialog = null },
            onDismiss = { dialog = null },
        )
        "language" -> OptionPicker(
            title = stringResource(R.string.settings_language),
            options = Language.options.map { it.first },
            label = { languageName(it) },
            selected = language,
            onPick = { dialog = null; if (it != language) onLanguage(it) },
            onDismiss = { dialog = null },
        )
    }
}

/** One setting: a toggle when [checked] is set, otherwise a row that opens something (or nothing). */
private class Entry(
    val icon: Int,
    val title: String,
    val subtitle: String?,
    val checked: Boolean? = null,
    val onClick: (() -> Unit)?,
) {
    fun matches(q: String) = title.contains(q, ignoreCase = true) || subtitle?.contains(q, ignoreCase = true) == true
}

/** A setting as a Material 3 Expressive segmented list item (its own card in the group). */
@Composable
private fun EntryRow(e: Entry, index: Int, count: Int) {
    val colors = MaterialTheme.colorScheme
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val leading: @Composable () -> Unit = { Icon(painterResource(e.icon), null, tint = colors.onSurfaceVariant) }
    val supporting: (@Composable () -> Unit)? = e.subtitle?.takeIf { it.isNotEmpty() }?.let { { Text(it) } }
    when {
        e.checked != null -> SegmentedListItem(
            checked = e.checked,
            onCheckedChange = { e.onClick?.invoke() },
            shapes = shapes,
            leadingContent = leading,
            supportingContent = supporting,
            trailingContent = { Switch(checked = e.checked, onCheckedChange = null) },
        ) { Text(e.title) }
        e.onClick != null -> SegmentedListItem(
            onClick = e.onClick,
            shapes = shapes,
            leadingContent = leading,
            supportingContent = supporting,
        ) { Text(e.title) }
        else -> SegmentedListItem(
            shapes = shapes,
            leadingContent = leading,
            supportingContent = supporting,
        ) { Text(e.title) }
    }
}

/** Material's search bar (collapsed form) at the top of the settings and the app lists. */
@Composable
private fun Search(query: String, onQuery: (String) -> Unit, placeholder: String) {
    val colors = MaterialTheme.colorScheme
    val field = rememberTextFieldState(query)
    LaunchedEffect(field) { snapshotFlow { field.text.toString() }.collect { onQuery(it) } }
    val state = rememberSearchBarState()
    SearchBar(
        state = state,
        inputField = {
            SearchBarDefaults.InputField(
                textFieldState = field,
                searchBarState = state,
                onSearch = { },
                placeholder = { Text(placeholder) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { field.clearText() }) {
                            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_search))
                        }
                    }
                } else null,
            )
        },
        colors = SearchBarDefaults.colors(containerColor = colors.surface),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

/** A page listing every app, with a search: pick one (with "None"), or switch several on. */
@Composable
private fun AppPickerPage(
    title: String,
    apps: List<AppEntry>,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    noneLabel: String?,
    selected: (AppEntry) -> Boolean,
    multi: Boolean,
    onToggle: (AppEntry?) -> Unit,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val iconPx = with(LocalDensity.current) { 40.dp.roundToPx() }
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val shown = remember(apps, q) { if (q.isEmpty()) apps else apps.filter { it.label.contains(q, ignoreCase = true) } }
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Column(Modifier.fillMaxSize().nestedScroll(bar.nestedScrollConnection).imePadding()) {
        LargeFlexibleTopAppBar(
            title = { Text(title) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.settings_back))
                }
            },
            windowInsets = WindowInsets.statusBarsIgnoringVisibility,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = colors.surfaceContainer,
                scrolledContainerColor = colors.surfaceContainer,
            ),
            scrollBehavior = bar,
        )
        Search(query, { query = it }, stringResource(R.string.settings_search_apps))
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            contentPadding = WindowInsets.navigationBars.asPaddingValues().let {
                PaddingValues(top = 16.dp, bottom = it.calculateBottomPadding() + 32.dp)
            },
        ) {
            if (noneLabel != null && q.isEmpty()) {
                item(key = "none") {
                    PickerRow(icon = null, label = noneLabel, on = apps.none(selected), multi = false, index = 0, count = 1) {
                        onToggle(null)
                    }
                    Spacer(Modifier.height(12.dp))
                }
            }
            if (shown.isEmpty()) item(key = "empty") {
                Text(
                    stringResource(R.string.settings_no_apps),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    textAlign = TextAlign.Center,
                )
            }
            itemsIndexed(shown, key = { _, app -> app.key }) { i, app ->
                val icon by produceState(cachedIcon(app), app.key) { if (value == null) value = loadIcon(app, iconPx) }
                PickerRow(icon = icon, label = app.label, on = selected(app), multi = multi, index = i, count = shown.size) {
                    onToggle(app)
                }
            }
        }
    }
}

@Composable
private fun PickerRow(icon: ImageBitmap?, label: String, on: Boolean, multi: Boolean, index: Int, count: Int, onClick: () -> Unit) {
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val leading: @Composable () -> Unit = { Box(Modifier.size(40.dp)) { icon?.let { Image(it, null, Modifier.size(40.dp)) } } }
    val label: @Composable () -> Unit = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) }
    if (multi) SegmentedListItem(
        checked = on,
        onCheckedChange = { onClick() },
        shapes = shapes,
        leadingContent = leading,
        trailingContent = { Switch(checked = on, onCheckedChange = null) },
        content = label,
    ) else SegmentedListItem(
        selected = on,
        onClick = onClick,
        shapes = shapes,
        leadingContent = leading,
        trailingContent = { RadioButton(selected = on, onClick = null) },
        content = label,
    )
}

@Composable
private fun languageName(tag: String): String =
    if (tag.isEmpty()) stringResource(R.string.settings_language_system)
    else Language.options.firstOrNull { it.first == tag }?.second ?: tag

/** How far a predictive back swipe has gone ([progress], 0..1), from which edge, and the fade once let go. */
private class BackProgress {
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
private fun predictiveBack(enabled: Boolean, onBack: () -> Unit): BackProgress {
    val state = remember { BackProgress() }
    val scope = rememberCoroutineScope()
    val currentOnBack by rememberUpdatedState(onBack)
    PredictiveBackHandler(enabled) { events ->
        try {
            events.collect { e ->
                state.fromLeft = e.swipeEdge == BackEventCompat.EDGE_LEFT
                state.progress.snapTo(e.progress)
            }
            state.exit.animateTo(1f, tween(150))
            currentOnBack()
        } catch (c: CancellationException) {
            scope.launch { state.progress.animateTo(0f, spring(stiffness = Spring.StiffnessMediumLow)) }
            throw c
        }
    }
    return state
}

/** Material's predictive back motion: shrink to 90%, shift 8dp with the swipe, round the corners. */
private fun Modifier.predictiveBackTransform(state: BackProgress): Modifier = graphicsLayer {
    val p = state.progress.value
    val scale = 1f - 0.1f * p
    scaleX = scale
    scaleY = scale
    translationX = (if (state.fromLeft) 1f else -1f) * 8.dp.toPx() * p
    alpha = 1f - state.exit.value
    shape = RoundedCornerShape(32.dp * p)
    clip = p > 0f
}
