package dev.simplelauncher

import android.Manifest
import android.annotation.SuppressLint
import android.app.WallpaperColors
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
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

    /** Whether the system can blur the wallpaper behind our window right now. */
    private val blurAvailable = mutableStateOf(false)
    private var blurListener: Consumer<Boolean>? = null
    private var lastBlurRadius = -1
    private var lastProgress = 0f

    /** Whether the current wallpaper is light, so text on it must be dark. */
    private val wallpaperIsLight = mutableStateOf(false)
    private var wallpaperListener: WallpaperManager.OnColorsChangedListener? = null

    private val homeRole =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { askForLocationOnce() }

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

        setContent {
            LauncherTheme {
                LauncherScreen(
                    vm = vm,
                    resetSignal = resetSignal.intValue,
                    blurAvailable = blurAvailable.value,
                    wallpaperColors = wallpaperTextColors(wallpaperIsLight.value),
                    onBackdropProgress = ::setWallpaperBlur,
                    onRequestLocation = ::requestLocation,
                    onExpandNotifications = ::expandNotifications,
                )
            }
        }

        watchWallpaper()
        hideStatusBar()

        if (savedInstanceState == null) {
            if (!askToBecomeHome()) askForLocationOnce()
        }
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
    private fun isLight(colors: WallpaperColors): Boolean {
        val tones = listOfNotNull(colors.primaryColor, colors.secondaryColor, colors.tertiaryColor)
        return tones.minOf { it.luminance() } > 0.45f
    }

    /** Dark status/navigation bar icons on a light wallpaper, light ones once the search dims it. */
    private fun updateSystemBars() {
        val dark = wallpaperIsLight.value && lastProgress < 0.5f
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = dark
            isAppearanceLightNavigationBars = dark
        }
    }

    override fun onDestroy() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            wallpaperListener?.let { WallpaperManager.getInstance(this).removeOnColorsChangedListener(it) }
        }
        super.onDestroy()
    }

    private fun askForLocationOnce() {
        if (!vm.hasLocationPermission() && !askedForLocation()) requestLocation()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val listener = Consumer<Boolean> { blurAvailable.value = it }
            blurListener = listener
            windowManager.addCrossWindowBlurEnabledListener(mainExecutor, listener)
        }
    }

    override fun onDetachedFromWindow() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            blurListener?.let { windowManager.removeCrossWindowBlurEnabledListener(it) }
        }
        super.onDetachedFromWindow()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    /** The status bar stays hidden; swiping in from the top edge shows it briefly. */
    private fun hideStatusBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.statusBars())
        }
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
        vm.refreshWeather()
    }

    override fun onStop() {
        super.onStop()
        // Coming back to the launcher always shows the calm home screen, never the search.
        resetSignal.intValue++
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Home button pressed while already on the launcher.
        resetSignal.intValue++
    }

    /** Blurs the wallpaper behind the window; [progress] runs from 0 (none) to 1 (full). */
    private fun setWallpaperBlur(progress: Float) {
        if ((progress < 0.5f) != (lastProgress < 0.5f)) {
            lastProgress = progress
            updateSystemBars()
        }
        lastProgress = progress
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || MAX_BLUR_DP == 0f) return
        val radius = (progress.coerceIn(0f, 1f) * MAX_BLUR_DP * resources.displayMetrics.density).roundToInt()
        if (radius == lastBlurRadius) return
        lastBlurRadius = radius
        window.setBackgroundBlurRadius(radius)
    }

    private fun askedForLocation(): Boolean =
        getSharedPreferences("launcher", MODE_PRIVATE).getBoolean("asked_location", false)

    private fun requestLocation() {
        getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("asked_location", true).apply()
        locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
    }

    private companion object {
        /** Wallpaper blur behind the search (Android 12+, when the system allows blur). */
        const val MAX_BLUR_DP = 24f
    }
}
