package dev.simplelauncher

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

    fun refreshScreenTime() {
        viewModelScope.launch {
            _screenTime.value = withContext(Dispatchers.IO) { runCatching { screenTimeRepo.todayMillis() }.getOrNull() }
        }
    }

    fun openScreenTime() {
        if (screenTimeRepo.hasAccess()) screenTimeRepo.openDashboard() else screenTimeRepo.openAccessSettings()
    }

    private val apps = MutableStateFlow<List<AppEntry>>(emptyList())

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

    private val _goal = MutableStateFlow(prefs.getInt("daily_goal_min", 0))
    /** The daily screen-time goal in minutes; 0 = no goal. */
    val goalMinutes: StateFlow<Int> = _goal.asStateFlow()

    fun setGoal(minutes: Int) {
        prefs.edit().putInt("daily_goal_min", minutes).apply()
        _goal.value = minutes
    }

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
