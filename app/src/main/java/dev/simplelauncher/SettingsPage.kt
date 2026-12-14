package dev.simplelauncher

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
    }
    val pausedCount = apps.count { it.component.packageName in paused }

    Box(
        Modifier
            .fillMaxSize()
            .background(colors.surface)
            // The home screen underneath gets no taps.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.statusBarsIgnoringVisibility)
                .navigationBarsPadding()
                .padding(bottom = 32.dp),
        ) {
            Row(Modifier.height(64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.settings_back), tint = colors.onSurface)
                }
            }
            Column(
                Modifier.fillMaxWidth().padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(painterResource(R.drawable.ic_launcher_flower), null, Modifier.size(120.dp).padding(bottom = 0.dp))
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, color = colors.onSurface)
                Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            }

            Section(stringResource(R.string.settings_section_home)) {
                Item(
                    stringResource(R.string.settings_home_app),
                    stringResource(if (home) R.string.settings_home_app_on else R.string.settings_home_app_off),
                    onClick = if (home) null else onSetHome,
                )
                Item(
                    stringResource(R.string.favourite_title),
                    favourite?.label ?: stringResource(R.string.settings_favourite_none),
                    onClick = { dialog = "favourite" },
                )
                Toggle(stringResource(R.string.settings_weather), stringResource(R.string.settings_weather_sub), showWeather) {
                    vm.setShowWeather(it)
                    if (it && !hasLocation) onRequestLocation()
                }
                Toggle(stringResource(R.string.settings_screen_time), stringResource(R.string.settings_screen_time_sub), showScreenTime) {
                    vm.setShowScreenTime(it)
                    if (it && !hasUsage) vm.openUsageAccessSettings()
                }
            }
            Section(stringResource(R.string.settings_section_mindful)) {
                Item(
                    stringResource(R.string.settings_paused),
                    if (pausedCount > 0) pluralStringResource(R.plurals.settings_paused_count, pausedCount, pausedCount)
                    else stringResource(R.string.settings_paused_none),
                    onClick = { dialog = "paused" },
                )
                Toggle(stringResource(R.string.settings_suggest), stringResource(R.string.settings_suggest_sub), suggest) {
                    vm.setSuggestPauses(it)
                    if (it && !hasUsage) vm.openUsageAccessSettings()
                }
                Toggle(stringResource(R.string.settings_weekly), stringResource(R.string.settings_weekly_sub), weekly) {
                    vm.setWeeklyCheckIn(it)
                    if (it && !hasUsage) vm.openUsageAccessSettings()
                }
                if (blockerAvailable) Item(
                    stringResource(R.string.blocker_title),
                    stringResource(if (blockerOn) R.string.blocker_on else R.string.blocker_off),
                    onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        }
                    },
                )
            }
            Section(stringResource(R.string.settings_section_search)) {
                Item(
                    stringResource(R.string.settings_web_search),
                    engine?.label ?: stringResource(R.string.not_set),
                    onClick = { dialog = "engine" },
                )
            }
            Section(stringResource(R.string.settings_section_language)) {
                Item(stringResource(R.string.settings_language), languageName(language), onClick = { dialog = "language" })
            }
            Section(stringResource(R.string.settings_section_about)) {
                Item(stringResource(R.string.settings_intro), null, onClick = {
                    onBack()
                    vm.restartOnboarding()
                })
                Item(stringResource(R.string.settings_version, version), null, onClick = null)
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
        "favourite" -> AppListDialog(
            title = stringResource(R.string.favourite_title),
            apps = apps,
            cachedIcon = vm::cachedIcon,
            loadIcon = vm::icon,
            noneLabel = stringResource(R.string.settings_favourite_none),
            selected = { it.key == favourite?.key },
            multi = false,
            onToggle = { app -> vm.setFavourite(app); dialog = null },
            onDismiss = { dialog = null },
        )
        "paused" -> AppListDialog(
            title = stringResource(R.string.settings_paused),
            // Paused ones first, then the rest by name.
            apps = remember(apps) { apps.sortedByDescending { it.component.packageName in paused } },
            cachedIcon = vm::cachedIcon,
            loadIcon = vm::icon,
            noneLabel = null,
            selected = { it.component.packageName in paused },
            multi = true,
            onToggle = { app -> app?.let { vm.setPaused(it, it.component.packageName !in paused) } },
            onDismiss = { dialog = null },
        )
    }
}

@Composable
private fun languageName(tag: String): String =
    if (tag.isEmpty()) stringResource(R.string.settings_language_system)
    else Language.options.firstOrNull { it.first == tag }?.second ?: tag

/** A titled group of rows in one rounded container. */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = colors.primary,
            modifier = Modifier.padding(start = 16.dp, bottom = 8.dp, top = 8.dp),
        )
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.surfaceContainer),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) { content() }
    }
}

@Composable
private fun Item(title: String, value: String?, onClick: (() -> Unit)?) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = value?.takeIf { it.isNotEmpty() }?.let { { Text(it) } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    )
}

@Composable
private fun Toggle(title: String, value: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = { Text(value) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable { onChange(!checked) },
    )
}

/** A scrolling list of every app: pick one (with "None"), or tick several. */
@Composable
private fun AppListDialog(
    title: String,
    apps: List<AppEntry>,
    cachedIcon: (AppEntry) -> ImageBitmap?,
    loadIcon: suspend (AppEntry, Int) -> ImageBitmap?,
    noneLabel: String?,
    selected: (AppEntry) -> Boolean,
    multi: Boolean,
    onToggle: (AppEntry?) -> Unit,
    onDismiss: () -> Unit,
) {
    val iconPx = with(LocalDensity.current) { 32.dp.roundToPx() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn(Modifier.heightIn(max = 440.dp)) {
                if (noneLabel != null) item {
                    Row(
                        Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).clickable { onToggle(null) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = apps.none(selected), onClick = { onToggle(null) })
                        Spacer(Modifier.width(8.dp))
                        Text(noneLabel, style = MaterialTheme.typography.bodyLarge)
                    }
                    HorizontalDivider(Modifier.padding(vertical = 4.dp))
                }
                items(apps, key = { it.key }) { app ->
                    val on = selected(app)
                    val icon by produceState(cachedIcon(app), app.key) { if (value == null) value = loadIcon(app, iconPx) }
                    Row(
                        Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).clickable { onToggle(app) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (multi) Checkbox(checked = on, onCheckedChange = { onToggle(app) })
                        else RadioButton(selected = on, onClick = { onToggle(app) })
                        Spacer(Modifier.width(8.dp))
                        Box(Modifier.size(32.dp)) { icon?.let { Image(it, null, Modifier.size(32.dp)) } }
                        Spacer(Modifier.width(12.dp))
                        Text(app.label, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_done)) } },
    )
}
