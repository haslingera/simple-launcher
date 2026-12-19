package dev.simplelauncher

import androidx.compose.ui.graphics.ImageBitmap
import android.os.Build
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val appRepo = AppRepository(app)
    private val weatherRepo = WeatherRepository(app)
    private val screenTimeRepo = ScreenTime(app)
    private val pausePrefs = app.getSharedPreferences("launcher", android.content.Context.MODE_PRIVATE)

    private val _screenTime = MutableStateFlow<Long?>(null)
    /** Foreground time today in ms; null until usage access is allowed. */
    val screenTime: StateFlow<Long?> = _screenTime.asStateFlow()

    private val _appTimes = MutableStateFlow<Map<String, Long>?>(null)
    /** Foreground time today in ms, per package (unused apps left out); null without usage access. */
    val appTimes: StateFlow<Map<String, Long>?> = _appTimes.asStateFlow()

    private val _appOpens = MutableStateFlow<Map<String, Int>?>(null)
    /** How often each app was opened today, per package; null without usage access. */
    val appOpens: StateFlow<Map<String, Int>?> = _appOpens.asStateFlow()

    /** The 7 days before today (most recent first), refreshed once a day; null without usage access. */
    private var history: List<ScreenTime.Today>? = null
    private var historyDay = -1L

    fun refreshScreenTime() {
        viewModelScope.launch {
            val today = withContext(Dispatchers.IO) { runCatching { screenTimeRepo.today() }.getOrNull() }
            _screenTime.value = today?.millis?.values?.sum()
            _appTimes.value = today?.millis
            _appOpens.value = today?.opens
            val day = LocalDate.now().toEpochDay()
            if (today != null && historyDay != day) {
                history = withContext(Dispatchers.IO) { runCatching { screenTimeRepo.pastDays(7) }.getOrNull() }
                historyDay = day
            }
            updateWeekly()
        }
    }

    // ---- Settings (all in the "launcher" preferences) ----

    private fun flag(key: String, default: Boolean) = MutableStateFlow(pausePrefs.getBoolean(key, default))
    private fun set(flow: MutableStateFlow<Boolean>, key: String, on: Boolean) {
        pausePrefs.edit().putBoolean(key, on).apply()
        flow.value = on
    }

    private val _themedIcons = flag("themed_icons", true)
    val themedIcons: StateFlow<Boolean> = _themedIcons.asStateFlow()
    fun setThemedIcons(on: Boolean) {
        set(_themedIcons, "themed_icons", on)
        refreshIconStyle()
    }

    /** Applies the icon style (and the wallpaper's current colours); reloads the apps if it changed. */
    fun refreshIconStyle() {
        if (appRepo.setThemed(_themedIcons.value)) reloadApps()
    }

    private val _showWeather = flag("show_weather", true)
    val showWeather: StateFlow<Boolean> = _showWeather.asStateFlow()
    fun setShowWeather(on: Boolean) = set(_showWeather, "show_weather", on)

    private val _showScreenTime = flag("show_screen_time", true)
    val showScreenTime: StateFlow<Boolean> = _showScreenTime.asStateFlow()
    fun setShowScreenTime(on: Boolean) = set(_showScreenTime, "show_screen_time", on)

    private val _suggestPauses = flag("suggest_pauses", true)
    val suggestPauses: StateFlow<Boolean> = _suggestPauses.asStateFlow()
    fun setSuggestPauses(on: Boolean) = set(_suggestPauses, "suggest_pauses", on)

    private val _weeklyCheckIn = flag("weekly_check_in", true)
    val weeklyCheckIn: StateFlow<Boolean> = _weeklyCheckIn.asStateFlow()
    fun setWeeklyCheckIn(on: Boolean) {
        set(_weeklyCheckIn, "weekly_check_in", on)
        updateWeekly()
    }

    // ---- Suggesting apps to pause ----

    /** Apps not to suggest again before a time: package → epoch ms. */
    private fun dismissed(): Map<String, Long> =
        pausePrefs.getStringSet("suggest_dismissed", null).orEmpty().mapNotNull {
            val (pkg, until) = it.split('|').takeIf { p -> p.size == 2 } ?: return@mapNotNull null
            until.toLongOrNull()?.let { u -> pkg to u }
        }.toMap()

    private fun dismiss(pkgs: Collection<String>) {
        val now = System.currentTimeMillis()
        val until = now + SUGGEST_SNOOZE_MS
        val next = dismissed().filterValues { it > now } + pkgs.associateWith { until }
        pausePrefs.edit().putStringSet("suggest_dismissed", next.map { (p, u) -> "$p|$u" }.toSet()).apply()
    }

    /** Whether [pkg] was used a lot: on at least 3 of the last 7 days (today included). */
    private fun usedALot(pkg: String): Boolean {
        val days = history ?: return false
        val today = ScreenTime.Today(_appTimes.value.orEmpty(), _appOpens.value.orEmpty())
        return (listOf(today) + days.take(6)).count { d ->
            (d.opens[pkg] ?: 0) >= SUGGEST_OPENS || (d.millis[pkg] ?: 0L) >= SUGGEST_MILLIS
        } >= SUGGEST_DAYS
    }

    private fun suggestable(app: AppEntry): Boolean {
        val pkg = app.component.packageName
        return !isPaused(app) && !isFavourite(app) && pkg != getApplication<Application>().packageName &&
            (dismissed()[pkg] ?: 0L) <= System.currentTimeMillis() && usedALot(pkg)
    }

    /** A suggestion to pause [app]: how often it was opened today, and its time over the last 7 days. */
    class Suggestion(val app: AppEntry, val opensToday: Int, val weekMillis: Long)

    /**
     * The suggestion for [app], the search's top match, or null. At most one app a day: once a
     * suggestion has shown for an app, no other is suggested until tomorrow.
     */
    fun suggestionFor(app: AppEntry?): Suggestion? {
        if (app == null || !_suggestPauses.value || !suggestable(app)) return null
        val pkg = app.component.packageName
        val day = LocalDate.now().toEpochDay()
        if (pausePrefs.getLong("suggest_day", -1L) == day && pausePrefs.getString("suggest_pkg", null) != pkg) return null
        return Suggestion(app, _appOpens.value?.get(pkg) ?: 0, weekMillis(pkg))
    }

    /** The card for [app] has shown: it is today's one suggestion. */
    fun suggestionShown(app: AppEntry) {
        pausePrefs.edit().putLong("suggest_day", LocalDate.now().toEpochDay())
            .putString("suggest_pkg", app.component.packageName).apply()
    }

    fun acceptSuggestion(app: AppEntry) {
        if (!isPaused(app)) togglePause(app)
        finishSuggestion()
    }

    /** "Not now": not suggested again for two weeks. */
    fun declineSuggestion(app: AppEntry) {
        dismiss(listOf(app.component.packageName))
        finishSuggestion()
    }

    /** Answered: nothing more is suggested today. */
    private fun finishSuggestion() {
        pausePrefs.edit().putLong("suggest_day", LocalDate.now().toEpochDay()).putString("suggest_pkg", "").apply()
    }

    private fun weekMillis(pkg: String): Long =
        (_appTimes.value?.get(pkg) ?: 0L) + history.orEmpty().take(6).sumOf { it.millis[pkg] ?: 0L }

    // ---- Weekly check-in ----

    /** One app in the weekly check-in: its time and opens over the last 7 days. */
    class WeekApp(val app: AppEntry, val millis: Long, val opens: Int, val suggested: Boolean)

    private val _weekly = MutableStateFlow<List<WeekApp>?>(null)
    /** The weekly check-in's apps when it is due, else null. */
    val weekly: StateFlow<List<WeekApp>?> = _weekly.asStateFlow()

    /**
     * Due once a week, on the first visit from Sunday on, after a full week of use (counted from
     * finishing the onboarding). Shows the 3 apps (not yet paused) with the most time over the
     * last 7 days; those used a lot are switched on.
     */
    private fun updateWeekly() {
        val days = history
        val sunday = LocalDate.now().with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
            .atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val since = pausePrefs.getLong("onboarded_at", 0L)
        val due = _weeklyCheckIn.value && _onboarded.value && days != null && since in 1..(sunday - 7 * DAY_MS) &&
            pausePrefs.getLong("weekly_shown", 0L) < sunday
        if (!due) { _weekly.value = null; return }
        val byPkg = apps.value.groupBy { it.component.packageName }
        val totals = HashMap<String, Long>()
        val opens = HashMap<String, Int>()
        days!!.forEach { d ->
            d.millis.forEach { (p, ms) -> totals[p] = (totals[p] ?: 0L) + ms }
            d.opens.forEach { (p, n) -> opens[p] = (opens[p] ?: 0) + n }
        }
        val list = totals.entries.sortedByDescending { it.value }
            .mapNotNull { (pkg, ms) ->
                val app = byPkg[pkg]?.firstOrNull() ?: return@mapNotNull null
                if (isPaused(app) || ms < 60_000) return@mapNotNull null
                val heavy = days.count { (it.opens[pkg] ?: 0) >= SUGGEST_OPENS || (it.millis[pkg] ?: 0L) >= SUGGEST_MILLIS } >= SUGGEST_DAYS
                WeekApp(app, ms, opens[pkg] ?: 0, heavy && !isFavourite(app))
            }
            .take(3)
        _weekly.value = list.takeIf { it.isNotEmpty() }
    }

    /** The check-in was answered: pause [pause], don't suggest the others for two weeks. */
    fun finishWeekly(pause: Set<String>) {
        val list = _weekly.value.orEmpty()
        list.filter { it.app.key in pause }.forEach { if (!isPaused(it.app)) togglePause(it.app) }
        dismiss(list.filter { it.app.key !in pause }.map { it.app.component.packageName })
        pausePrefs.edit().putLong("weekly_shown", System.currentTimeMillis()).apply()
        _weekly.value = null
    }

    /** Settings: every app, for the paused-apps list. */
    fun setPaused(app: AppEntry, on: Boolean) { if (isPaused(app) != on) togglePause(app) }

    private val _pausedApps = MutableStateFlow(pausePrefs.getStringSet("paused_apps", null)?.toSet() ?: emptySet())
    /** Packages that wait a moment before opening (see the pause screen). */
    val pausedApps: StateFlow<Set<String>> = _pausedApps.asStateFlow()

    fun isPaused(app: AppEntry) = app.component.packageName in _pausedApps.value

    fun togglePause(app: AppEntry) {
        val pkg = app.component.packageName
        val next = if (pkg in _pausedApps.value) _pausedApps.value - pkg else _pausedApps.value + pkg
        pausePrefs.edit().putStringSet("paused_apps", next).apply()
        _pausedApps.value = next
    }

    private val _favouriteKey = MutableStateFlow(pausePrefs.getString("favourite_app", null))

    /** Whether [app] is the one favourite shown on the home screen. */
    fun isFavourite(app: AppEntry) = app.key == _favouriteKey.value

    /** Makes [app] the home screen's favourite, or removes it if it already is. */
    fun toggleFavourite(app: AppEntry) {
        val next = if (isFavourite(app)) null else app.key
        pausePrefs.edit().putString("favourite_app", next).apply()
        _favouriteKey.value = next
    }

    fun clearFavourite() {
        pausePrefs.edit().remove("favourite_app").apply()
        _favouriteKey.value = null
    }

    fun openScreenTime() {
        if (screenTimeRepo.hasAccess()) screenTimeRepo.openDashboard() else screenTimeRepo.openAccessSettings()
    }

    private val apps = MutableStateFlow<List<AppEntry>>(emptyList())
    /** Every launchable app, sorted by name. */
    val allApps: StateFlow<List<AppEntry>> = apps.asStateFlow()

    private val _onboarded = MutableStateFlow(pausePrefs.getBoolean("onboarded", false))
    /** Whether the first-run onboarding has been finished. */
    val onboarded: StateFlow<Boolean> = _onboarded.asStateFlow()

    fun finishOnboarding() {
        val e = pausePrefs.edit().putBoolean("onboarded", true)
        if (!pausePrefs.contains("onboarded_at")) e.putLong("onboarded_at", System.currentTimeMillis())
        e.apply()
        _onboarded.value = true
    }

    /** Settings: show the introduction again. */
    fun restartOnboarding() {
        pausePrefs.edit().putBoolean("onboarded", false).apply()
        _onboarded.value = false
    }

    /** Re-reads the cached weather, e.g. after the language changed (its labels are localised). */
    /** Reads the settings again: the settings screens have their own copy of this model. */
    fun reloadSettings() {
        _showWeather.value = pausePrefs.getBoolean("show_weather", true)
        _themedIcons.value = pausePrefs.getBoolean("themed_icons", true)
        refreshIconStyle()
        _showScreenTime.value = pausePrefs.getBoolean("show_screen_time", true)
        _suggestPauses.value = pausePrefs.getBoolean("suggest_pauses", true)
        _weeklyCheckIn.value = pausePrefs.getBoolean("weekly_check_in", true)
        _pausedApps.value = pausePrefs.getStringSet("paused_apps", null)?.toSet() ?: emptySet()
        _favouriteKey.value = pausePrefs.getString("favourite_app", null)
        _onboarded.value = pausePrefs.getBoolean("onboarded", false)
        _engine.value = prefs.getString("search_engine", null)?.let { name -> SearchEngine.entries.firstOrNull { it.name == name } }
    }

    fun reloadWeatherText() {
        weatherRepo.cached()?.let { _weather.value = it }
    }

    fun hasUsageAccess() = screenTimeRepo.hasAccess()

    fun openUsageAccessSettings() = screenTimeRepo.openAccessSettings()

    /** Makes [app] the favourite, or removes the favourite when null. */
    fun setFavourite(app: AppEntry?) {
        if (app == null) clearFavourite() else if (!isFavourite(app)) toggleFavourite(app)
    }

    fun favouriteKey() = _favouriteKey.value

    /** The one favourite app on the home screen, if any (and still installed). */
    val favourite: StateFlow<AppEntry?> = combine(apps, _favouriteKey) { list, key -> key?.let { k -> list.firstOrNull { it.key == k } } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    private val pickMemory = PickMemory(pausePrefs)
    /** Bumped when the learned picks are forgotten, so the results are ranked again. */
    private val _learned = MutableStateFlow(0)
    private val _hasLearned = MutableStateFlow(!pickMemory.isEmpty())
    /** Whether the search has learned anything from your picks (the settings offer to forget it). */
    val hasLearned: StateFlow<Boolean> = _hasLearned.asStateFlow()

    val results: StateFlow<List<AppEntry>> = combine(apps, _query, _learned) { list, q, _ ->
        searchApps(list, q) { nq, app -> pickMemory.weight(nq, app.key) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** You opened [app] after typing [typed] in the search: remember it for that. */
    fun learnPick(app: AppEntry, typed: String) {
        val q = normalizeQuery(typed.trim())
        if (q.isEmpty()) return
        // Saved now, but the results on screen keep their order: re-ranking them here made the
        // list reorder under your finger as you tapped. The next search uses what was learned.
        pickMemory.record(q, app.key)
        _hasLearned.value = true
    }

    /** Forget what the search learned from your picks. */
    fun forgetPicks() {
        pickMemory.clear()
        _learned.value++
        _hasLearned.value = false
    }

    private val _weather = MutableStateFlow(weatherRepo.cached())
    val weather: StateFlow<Weather?> = _weather.asStateFlow()

    private val prefs = app.getSharedPreferences("launcher", android.content.Context.MODE_PRIVATE)
    private val _engine = MutableStateFlow(
        prefs.getString("search_engine", null)?.let { name -> SearchEngine.entries.firstOrNull { it.name == name } }
    )
    /** The chosen web search engine; null until the user picks one. */
    val engine: StateFlow<SearchEngine?> = _engine.asStateFlow()

    fun setEngine(engine: SearchEngine) {
        prefs.edit().putString("search_engine", engine.name).apply()
        _engine.value = engine
    }

    fun searchWeb(engine: SearchEngine, query: String): Boolean = searchWeb(getApplication(), engine, query)

    private var weatherJob: Job? = null
    private val stopWatching: () -> Unit

    init {
        // Installs from before the check-in existed: count the week from now.
        if (_onboarded.value && !pausePrefs.contains("onboarded_at")) {
            pausePrefs.edit().putLong("onboarded_at", System.currentTimeMillis()).apply()
        }
        appRepo.setThemed(_themedIcons.value)
        reloadApps()
        stopWatching = appRepo.watch { reloadApps() }
    }

    fun reloadApps() {
        viewModelScope.launch {
            apps.value = withContext(Dispatchers.IO) { appRepo.loadApps() }
            // Warm the icon cache so results show their icons on the first frame.
            withContext(Dispatchers.IO) { apps.value.forEach { appRepo.icon(it, appRepo.iconSizePx) } }
        }
    }

    fun setQuery(q: String) {
        _query.value = q
    }

    fun launch(app: AppEntry): Boolean = appRepo.launch(app)

    fun cachedIcon(app: AppEntry) = appRepo.cachedIcon(app)

    /**
     * The favourite's icon on the home screen: the bare themed symbol (glyph = true) whenever the
     * app has one, otherwise its normal icon.
     */
    fun cachedFavouriteIcon(app: AppEntry): FavouriteIcon? =
        appRepo.cachedGlyph(app)?.let { FavouriteIcon(it, glyph = true) }
            ?: appRepo.cachedIcon(app)?.takeIf { Build.VERSION.SDK_INT < 33 }?.let { FavouriteIcon(it, glyph = false) }

    suspend fun favouriteIcon(app: AppEntry, glyphPx: Int, iconPx: Int): FavouriteIcon? = withContext(Dispatchers.IO) {
        appRepo.glyph(app, glyphPx)?.let { FavouriteIcon(it, glyph = true) }
            ?: appRepo.icon(app, iconPx)?.let { FavouriteIcon(it, glyph = false) }
    }

    suspend fun icon(app: AppEntry, sizePx: Int) = withContext(Dispatchers.IO) { appRepo.icon(app, sizePx) }

    fun openAppInfo(app: AppEntry) = appRepo.openAppInfo(app)

    suspend fun shortcuts(app: AppEntry) = withContext(Dispatchers.IO) { appRepo.shortcuts(app) }

    suspend fun shortcutIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? =
        withContext(Dispatchers.IO) { appRepo.shortcutIcon(shortcut, sizePx) }

    fun startShortcut(shortcut: AppShortcut) = appRepo.startShortcut(shortcut)

    fun canUninstall(app: AppEntry) = appRepo.canUninstall(app)

    fun uninstall(app: AppEntry) = appRepo.uninstall(app)

    /** Refreshes the weather if the cached value is older than 30 minutes (or [force]). */
    fun refreshWeather(force: Boolean = false) {
        val age = System.currentTimeMillis() - (_weather.value?.fetchedAt ?: 0)
        if (!force && age < 30 * 60 * 1000) return
        if (weatherJob?.isActive == true) return
        weatherJob = viewModelScope.launch {
            weatherRepo.fetch()?.let { _weather.value = it }
        }
    }

    fun hasLocationPermission() = weatherRepo.hasLocationPermission()

    override fun onCleared() {
        stopWatching()
    }
}

private const val SUGGEST_OPENS = 10
private const val SUGGEST_MILLIS = 45 * 60_000L
private const val SUGGEST_DAYS = 3
private const val DAY_MS = 24 * 60 * 60_000L
private const val SUGGEST_SNOOZE_MS = 14 * DAY_MS

/** The favourite bubble's picture; a glyph is a white symbol to tint, not a finished icon. */
data class FavouriteIcon(val bitmap: androidx.compose.ui.graphics.ImageBitmap, val glyph: Boolean)
