package dev.simplelauncher

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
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
            LauncherScreen(
                vm = vm,
                resetSignal = resetSignal.intValue,
                blurAvailable = blurAvailable.value,
                onBackdropProgress = ::setWallpaperBlur,
                onRequestLocation = ::requestLocation,
            )
        }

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
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        val radius = (progress * MAX_BLUR_DP * resources.displayMetrics.density).roundToInt()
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
        const val MAX_BLUR_DP = 28f
    }
}
