package dev.simplelauncher

import android.os.Build
import android.content.Intent
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.EnterTransition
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
import androidx.compose.material3.Scaffold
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
 * Simple Launcher's settings ([SettingsActivity]), opened by typing "settings" in the search or
 * long-pressing the home screen. Its own screen, so Android draws the open, close and
 * predictive back animations, exactly as for its own settings.
 */
@Composable
fun SettingsPage(
    vm: LauncherViewModel,
    isHome: () -> Boolean,
    onSetHome: () -> Unit,
    onRequestLocation: () -> Unit,
    language: String,
    onLanguage: (String) -> Unit,
    /** Opens an app list: "favourite" or "paused". */
    onOpenApps: (String) -> Unit,
    onShowIntro: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme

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
    val hasLearned by vm.hasLearned.collectAsStateWithLifecycle()
    val showWeather by vm.showWeather.collectAsStateWithLifecycle()
    val themedIcons by vm.themedIcons.collectAsStateWithLifecycle()
    val showScreenTime by vm.showScreenTime.collectAsStateWithLifecycle()
    val suggest by vm.suggestPauses.collectAsStateWithLifecycle()
    val weekly by vm.weeklyCheckIn.collectAsStateWithLifecycle()

    var dialog by remember { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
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
                favourite?.label ?: stringResource(R.string.settings_favourite_none), onClick = { onOpenApps("favourite") }),
            // Themed icons only exist from Android 13 on.
            if (Build.VERSION.SDK_INT >= 33) Entry(R.drawable.ic_s_palette, stringResource(R.string.settings_themed_icons),
                stringResource(R.string.settings_themed_icons_sub),
                checked = themedIcons, onClick = { vm.setThemedIcons(!themedIcons) }) else null,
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
                else stringResource(R.string.settings_paused_none), onClick = { onOpenApps("paused") }),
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
            // The search learns which app you open for what you type; this forgets it.
            Entry(R.drawable.ic_s_history, stringResource(R.string.settings_forget_picks),
                stringResource(if (hasLearned) R.string.settings_forget_picks_desc else R.string.settings_forget_picks_none),
                onClick = if (hasLearned) vm::forgetPicks else null),
        ),
        stringResource(R.string.settings_section_language) to listOf(
            Entry(R.drawable.ic_s_language, stringResource(R.string.settings_language), languageName(language),
                onClick = { dialog = "language" }),
        ),
        stringResource(R.string.settings_section_about) to listOf(
            Entry(R.drawable.ic_s_replay, stringResource(R.string.settings_intro), null, onClick = {
                onShowIntro()
            }),
            Entry(R.drawable.ic_s_info, stringResource(R.string.settings_version, version), null, onClick = null),
        ),
    )

    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        // Material 3 Expressive's segmented lists sit on the surface-container colour.
        containerColor = colors.surfaceContainer,
        topBar = {
            // No back button: the settings are a screen of their own; back (or home) leaves.
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surfaceContainer,
                    scrolledContainerColor = colors.surfaceContainer,
                ),
                scrollBehavior = bar,
            )
        },
    ) { padding ->
        val q = query.trim()
        val shown = sections.map { (title, entries) ->
            title to if (q.isEmpty()) entries else entries.filter { it.matches(q) }
        }.filter { it.second.isNotEmpty() }
        LazyColumn(
            Modifier.fillMaxSize().imePadding(),
            contentPadding = PaddingValues(
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 32.dp,
            ),
        ) {
            item(key = "search") {
                Search(query, { query = it }, stringResource(R.string.settings_search))
                Spacer(Modifier.height(8.dp))
            }
            if (shown.isEmpty()) item(key = "none") {
                Text(
                    stringResource(R.string.settings_no_results),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    textAlign = TextAlign.Center,
                )
            }
            for ((title, entries) in shown) {
                item(key = title) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.primary,
                        modifier = Modifier.padding(start = 32.dp, top = 16.dp, bottom = 8.dp),
                    )
                }
                itemsIndexed(entries, key = { _, e -> title + e.icon }) { i, e ->
                    Box(Modifier.padding(horizontal = 16.dp, vertical = ListItemDefaults.SegmentedGap / 2)) {
                        EntryRow(e, i, entries.size)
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
    /** The same matching as the app search (see [SearchKey]), on the title or the description. */
    fun matches(q: String): Boolean {
        val nq = normalizeQuery(q)
        if (nq.isEmpty()) return false
        return SearchKey(title).score(nq) != null || subtitle?.let { SearchKey(it).score(nq) } != null
    }
}

/** A setting as a Material 3 Expressive segmented list item (its own card in the group). */
@Composable
private fun EntryRow(e: Entry, index: Int, count: Int) {
    val colors = MaterialTheme.colorScheme
    val shapes = ListItemDefaults.segmentedShapes(index, count)
    val leading: @Composable () -> Unit = { Icon(painterResource(e.icon), null) }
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
    // The same search as on the home screen, best matches first.
    val shown = remember(apps, q) { if (q.isEmpty()) apps else searchApps(apps, q, limit = Int.MAX_VALUE) }
    val bar = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(bar.nestedScrollConnection),
        containerColor = colors.surfaceContainer,
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.settings_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surfaceContainer,
                    scrolledContainerColor = colors.surfaceContainer,
                ),
                scrollBehavior = bar,
            )
        },
    ) { padding ->
    Column(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding()).imePadding()) {
        Search(query, { query = it }, stringResource(R.string.settings_search_apps))
        LazyColumn(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            contentPadding = PaddingValues(top = 16.dp, bottom = padding.calculateBottomPadding() + 32.dp),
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
                val icon by produceState(cachedIcon(app), app.iconKey) { value = cachedIcon(app) ?: loadIcon(app, iconPx) }
                PickerRow(icon = icon, label = app.label, on = selected(app), multi = multi, index = i, count = shown.size) {
                    onToggle(app)
                }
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


/** The app lists of the settings ([AppPickerActivity]): "favourite" (pick one) or "paused" (switch several). */
@Composable
fun AppPickerScreen(vm: LauncherViewModel, mode: String, onBack: () -> Unit) {
    val apps by vm.allApps.collectAsStateWithLifecycle()
    val paused by vm.pausedApps.collectAsStateWithLifecycle()
    val favourite by vm.favourite.collectAsStateWithLifecycle()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer)) {
        if (mode == "favourite") AppPickerPage(
            title = stringResource(R.string.favourite_title),
            // The current favourite first, like the paused ones.
            apps = remember(apps) { apps.sortedByDescending { it.key == favourite?.key } },
            cachedIcon = vm::cachedIcon,
            loadIcon = vm::icon,
            noneLabel = stringResource(R.string.settings_favourite_none),
            selected = { it.key == favourite?.key },
            multi = false,
            onToggle = { app -> vm.setFavourite(app); onBack() },
            onBack = onBack,
        ) else {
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
                onBack = onBack,
            )
        }
    }
}
