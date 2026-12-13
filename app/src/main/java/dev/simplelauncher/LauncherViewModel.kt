package dev.simplelauncher

import androidx.compose.ui.graphics.ImageBitmap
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

class LauncherViewModel(app: Application) : AndroidViewModel(app) {

    private val appRepo = AppRepository(app)
    private val weatherRepo = WeatherRepository(app)
    private val screenTimeRepo = ScreenTime(app)

    private val _screenTime = MutableStateFlow<Long?>(null)
    /** Foreground time today in ms; null until usage access is allowed. */
    val screenTime: StateFlow<Long?> = _screenTime.asStateFlow()

    private val _appTimes = MutableStateFlow<Map<String, Long>?>(null)
    /** Foreground time today in ms, per package (unused apps left out); null without usage access. */
    val appTimes: StateFlow<Map<String, Long>?> = _appTimes.asStateFlow()

    private val _appOpens = MutableStateFlow<Map<String, Int>?>(null)
    /** How often each app was opened today, per package; null without usage access. */
    val appOpens: StateFlow<Map<String, Int>?> = _appOpens.asStateFlow()

    fun refreshScreenTime() {
        viewModelScope.launch {
            val today = withContext(Dispatchers.IO) { runCatching { screenTimeRepo.today() }.getOrNull() }
            _screenTime.value = today?.millis?.values?.sum()
            _appTimes.value = today?.millis
            _appOpens.value = today?.opens
        }
    }

    private val pausePrefs = app.getSharedPreferences("launcher", android.content.Context.MODE_PRIVATE)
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
        pausePrefs.edit().putBoolean("onboarded", true).apply()
        _onboarded.value = true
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

    val results: StateFlow<List<AppEntry>> = combine(apps, _query) { list, q -> searchApps(list, q) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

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
