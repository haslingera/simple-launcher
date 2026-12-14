package dev.simplelauncher

import android.content.Intent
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import android.provider.Settings
import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.ListItem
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
    BackHandler(onBack = onBack)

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
    BackHandler(enabled = sub != null) { sub = null }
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
            .background(colors.surfaceContainer)
            // The home screen underneath gets no taps.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        AnimatedContent(
            targetState = sub,
            transitionSpec = {
                val inward = targetState != null
                (slideInHorizontally { w -> if (inward) w / 4 else -w / 4 } + fadeIn()) togetherWith
                    (slideOutHorizontally { w -> if (inward) -w / 4 else w / 4 } + fadeOut())
            },
            label = "settings page",
        ) { page ->
            when (page) {
                "favourite" -> AppPickerPage(
                    title = stringResource(R.string.favourite_title),
                    apps = apps,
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
                else -> Column(
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(scroll)
                        .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                        .navigationBarsPadding()
                        .imePadding()
                        .padding(bottom = 32.dp),
                ) {
                    // No back button: the settings are a place of their own; back (or home) leaves.
                    Row(
                        Modifier.fillMaxWidth().padding(start = 28.dp, end = 20.dp, top = 40.dp, bottom = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            stringResource(R.string.settings_title),
                            style = MaterialTheme.typography.displaySmall,
                            color = colors.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Box(
                            Modifier.size(48.dp).clip(CircleShape).background(colors.surfaceBright),
                            contentAlignment = Alignment.Center,
                        ) { Image(painterResource(R.drawable.ic_launcher_flower), null, Modifier.size(48.dp)) }
                    }
                    SearchPill(query, { query = it }, stringResource(R.string.settings_search))
                    Spacer(Modifier.height(16.dp))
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
                        entries.forEachIndexed { i, e -> EntryRow(e, segmentShape(i, entries.size)) }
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

/**
 * Material 3 Expressive's segmented list: each row is its own card, 2dp apart, with big corners
 * only where the group starts and ends.
 */
private fun segmentShape(index: Int, count: Int): RoundedCornerShape {
    val big = 24.dp
    val small = 4.dp
    return RoundedCornerShape(
        topStart = if (index == 0) big else small,
        topEnd = if (index == 0) big else small,
        bottomStart = if (index == count - 1) big else small,
        bottomEnd = if (index == count - 1) big else small,
    )
}

@Composable
private fun EntryRow(e: Entry, shape: Shape) {
    val colors = MaterialTheme.colorScheme
    ListItem(
        leadingContent = { Icon(painterResource(e.icon), null, tint = colors.onSurfaceVariant) },
        headlineContent = { Text(e.title) },
        supportingContent = e.subtitle?.takeIf { it.isNotEmpty() }?.let { { Text(it) } },
        trailingContent = e.checked?.let { { Switch(checked = it, onCheckedChange = null) } },
        colors = ListItemDefaults.colors(containerColor = colors.surfaceBright),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .clip(shape)
            .then(if (e.onClick != null) Modifier.clickable(onClick = e.onClick) else Modifier),
    )
}

/** The rounded search field at the top of the settings and the app lists. */
@Composable
private fun SearchPill(query: String, onQuery: (String) -> Unit, placeholder: String) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .height(56.dp)
            .clip(CircleShape)
            .background(colors.surfaceBright)
            .padding(start = 20.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(R.drawable.ic_search), null, tint = colors.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        BasicTextField(
            value = query,
            onValueChange = onQuery,
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
            cursorBrush = SolidColor(colors.primary),
            modifier = Modifier.weight(1f),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) IconButton(onClick = { onQuery("") }) {
            Icon(painterResource(R.drawable.ic_close), stringResource(R.string.clear_search), tint = colors.onSurfaceVariant)
        }
    }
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
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
            .imePadding(),
    ) {
        Row(Modifier.height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.settings_back), tint = colors.onSurface)
            }
        }
        Text(
            title,
            style = MaterialTheme.typography.displaySmall,
            color = colors.onSurface,
            modifier = Modifier.padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 24.dp),
        )
        SearchPill(query, { query = it }, stringResource(R.string.settings_search_apps))
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = WindowInsets.navigationBars.asPaddingValues().let {
                PaddingValues(top = 16.dp, bottom = it.calculateBottomPadding() + 32.dp)
            },
        ) {
            if (noneLabel != null && q.isEmpty()) {
                item(key = "none") {
                    PickerRow(
                        icon = null, label = noneLabel, on = apps.none(selected), multi = false,
                        shape = segmentShape(0, 1), onClick = { onToggle(null) },
                    )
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
                PickerRow(
                    icon = icon, label = app.label, on = selected(app), multi = multi,
                    shape = segmentShape(i, shown.size), onClick = { onToggle(app) },
                )
            }
        }
    }
}

@Composable
private fun PickerRow(icon: ImageBitmap?, label: String, on: Boolean, multi: Boolean, shape: Shape, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    ListItem(
        leadingContent = {
            Box(Modifier.size(40.dp)) { icon?.let { Image(it, null, Modifier.size(40.dp)) } }
        },
        headlineContent = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        trailingContent = {
            if (multi) Switch(checked = on, onCheckedChange = null) else RadioButton(selected = on, onClick = null)
        },
        colors = ListItemDefaults.colors(containerColor = colors.surfaceBright),
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 1.dp)
            .clip(shape)
            .clickable(onClick = onClick),
    )
}

@Composable
private fun languageName(tag: String): String =
    if (tag.isEmpty()) stringResource(R.string.settings_language_system)
    else Language.options.firstOrNull { it.first == tag }?.second ?: tag

