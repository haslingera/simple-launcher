package dev.simplelauncher

import android.Manifest
import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import java.util.function.Consumer
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    /** Bumped whenever the launcher should drop back to the plain home screen. */
    private val resetSignal = mutableIntStateOf(0)

    /** Bumped whenever the home screen comes back into view, for the cards' pop-in. */
    private val returnSignal = mutableIntStateOf(0)

    /** Bumped when home is pressed (or swiped) while the launcher is already on screen. */
    private val homeSignal = mutableIntStateOf(0)
    private var started = false

    /** Simple Launcher's settings page, over the home screen. */
    private val settingsOpen = mutableStateOf(false)
    private val language = mutableStateOf("")

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(Language.wrap(newBase))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean("settings", settingsOpen.value)
    }

    private var lastProgress = 0f

    /** Whether the current wallpaper is light, so text on it must be dark. */
    private val wallpaperIsLight = mutableStateOf(false)
    private var wallpaperListener: WallpaperManager.OnColorsChangedListener? = null

    private val homeRole =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) vm.refreshWeather(force = true)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // Restarted for a new language: keep the settings page open, and redo the weather's words.
        settingsOpen.value = savedInstanceState?.getBoolean("settings") ?: false
        language.value = Language.current(this)
        vm.reloadWeatherText()

        setContent {
            LauncherTheme {
                val onboarded by vm.onboarded.collectAsState()
                if (!onboarded) {
                    Onboarding(
                        vm = vm,
                        isHome = ::isDefaultHome,
                        onSetHome = { askToBecomeHome() },
                        onAllowLocation = ::requestLocation,
                    )
                    return@LauncherTheme
                }
                LauncherScreen(
                    vm = vm,
                    resetSignal = resetSignal.intValue,
                    returnSignal = returnSignal.intValue,
                    homeSignal = homeSignal.intValue,
                    wallpaperColors = wallpaperTextColors(wallpaperIsLight.value),
                    onBackdropProgress = ::onSearchProgress,
                    onRequestLocation = ::requestLocation,
                    onExpandNotifications = ::expandNotifications,
                    onOpenSettings = { settingsOpen.value = true },
                )
                if (settingsOpen.value) {
                    SettingsPage(
                        vm = vm,
                        isHome = ::isDefaultHome,
                        onSetHome = { askToBecomeHome() },
                        onRequestLocation = ::requestLocation,
                        language = language.value,
                        onLanguage = { Language.set(this, it) },
                        onBack = { settingsOpen.value = false },
                    )
                }
            }
        }

        watchWallpaper()
    }

    private fun isDefaultHome(): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return packageManager.resolveActivity(home, 0)?.activityInfo?.packageName == packageName
    }

    /**
     * Asks the user to make this their default home app, if it isn't already.
     * Returns true if a prompt was shown.
     */
    private fun askToBecomeHome(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = getSystemService(RoleManager::class.java) ?: return false
            if (!roles.isRoleAvailable(RoleManager.ROLE_HOME) || roles.isRoleHeld(RoleManager.ROLE_HOME)) return false
            homeRole.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
            return true
        }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val current = packageManager.resolveActivity(home, 0)?.activityInfo?.packageName
        if (current == packageName) return false
        homeRole.launch(Intent(Settings.ACTION_HOME_SETTINGS))
        return true
    }

    private fun watchWallpaper() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O_MR1) return
        val wm = WallpaperManager.getInstance(this)
        fun update(colors: WallpaperColors?) {
            wallpaperIsLight.value = colors?.let(::isLight) ?: false
            updateSystemBars()
        }
        update(runCatching { wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM) }.getOrNull())
        val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
            if (which and WallpaperManager.FLAG_SYSTEM != 0) update(colors)
        }
        wallpaperListener = listener
        wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
    }

    /**
     * Light text is preferred; dark text only when the wallpaper is light all over, i.e. even
     * its darkest main colour is light. (Android's "supports dark text" hint, and an average,
     * both pick dark text for mid-grey wallpapers with some light areas, where white reads better.)
     */
    @androidx.annotation.RequiresApi(Build.VERSION_CODES.O_MR1)
    private fun isLight(colors: WallpaperColors): Boolean {
        val tones = listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor)
        return tones.minOf { it.luminance() } > 0.45f
    }

    /**
     * Dark status/navigation bar icons on a light wallpaper; once the search's background is up,
     * dark icons in light mode and light ones in dark mode.
     */
    private fun updateSystemBars() {
        val nightMode = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val dark = if (lastProgress < 0.5f) wallpaperIsLight.value else !nightMode
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
        hideStatusBar()
    }

    /** No status bar on the launcher; a swipe in from the top edge shows it briefly. */
    private fun hideStatusBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(androidx.core.view.WindowInsetsCompat.Type.statusBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Coming back from the notification shade or a dialog can bring the bar back.
        if (hasFocus) hideStatusBar()
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            wallpaperListener?.let { WallpaperManager.getInstance(this).removeOnColorsChangedListener(it) }
        }
        super.onDestroy()
    }



    /**
     * Pulls down the notification shade. There is no public API for this; launchers use
     * StatusBarManager.expandNotificationsPanel(), which needs EXPAND_STATUS_BAR.
     */
    @SuppressLint("WrongConstant")
    private fun expandNotifications() {
        runCatching {
            val statusBar = getSystemService("statusbar")
            Class.forName("android.app.StatusBarManager")
                .getMethod("expandNotificationsPanel")
                .invoke(statusBar)
        }
    }

    override fun onResume() {
        super.onResume()
        hideStatusBar()
        vm.refreshWeather()
        vm.refreshScreenTime()
    }

    override fun onStart() {
        super.onStart()
        started = true
        returnSignal.intValue++
    }

    override fun onStop() {
        super.onStop()
        started = false
        // Coming back to the launcher always shows the calm home screen, never the search.
        resetSignal.intValue++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home pressed or swiped while already on the launcher: close the search with the
        // same animation as back, instead of snapping everything at once (which overlapped
        // with the keyboard and the system's own gesture animation). Not on screen: reset.
        if (started) homeSignal.intValue++ else resetSignal.intValue++
        settingsOpen.value = false
    }

    /** The search's opaque background fades in with [progress] (0 = home, 1 = open). */
    private fun onSearchProgress(progress: Float) {
        if ((progress < 0.5f) != (lastProgress < 0.5f)) {
            lastProgress = progress
            updateSystemBars()
        }
        lastProgress = progress
    }


    private fun requestLocation() {
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("asked_location", true).apply()
        locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }


}
