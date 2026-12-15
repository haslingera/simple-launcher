package dev.simplelauncher

import android.Manifest
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels

/**
 * Simple Launcher's settings, as its own screen: Android draws the opening, closing and
 * predictive back animations (with the home screen showing behind), like its own settings.
 */
class SettingsActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    private val homeRole = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

    private val locationPermission =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) vm.refreshWeather(force = true)
        }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Language.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Opened from the home screen, Android covers the page with a splash screen and then
        // wipes it away top-down: the flicker. Taking over that exit (the official way) and
        // removing the splash at once shows the page as soon as it's drawn.
        if (Build.VERSION.SDK_INT >= 31) splashScreen.setOnExitAnimationListener { it.remove() }
        setContent {
            LauncherTheme {
                SettingsPage(
                    vm = vm,
                    isHome = { HomeApp.isDefault(this) },
                    onSetHome = { HomeApp.request(this, homeRole) },
                    onRequestLocation = {
                        getSharedPreferences("launcher", MODE_PRIVATE).edit().putBoolean("asked_location", true).apply()
                        locationPermission.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                    language = Language.current(this),
                    onLanguage = { Language.set(this, it) },
                    onOpenApps = { mode -> startActivity(Intent(this, AppPickerActivity::class.java).putExtra(AppPickerActivity.MODE, mode)) },
                    onShowIntro = {
                        vm.restartOnboarding()
                        finish()
                    },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // An app list may have changed the favourite or the paused apps.
        vm.reloadSettings()
    }
}

/** One of the settings' app lists: the favourite ("favourite") or the paused apps ("paused"). */
class AppPickerActivity : ComponentActivity() {

    private val vm: LauncherViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Language.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra(MODE) ?: "paused"
        setContent {
            LauncherTheme {
                AppPickerScreen(vm, mode, onBack = ::finish)
            }
        }
    }

    companion object {
        const val MODE = "mode"
    }
}

/** Whether Simple Launcher is the home app, and asking to become it. */
object HomeApp {
    fun isDefault(context: Context): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.resolveActivity(home, 0)?.activityInfo?.packageName == context.packageName
    }

    /** Asks to become the home app, if it isn't already. Returns true if a prompt was shown. */
    fun request(activity: ComponentActivity, launcher: ActivityResultLauncher<Intent>): Boolean {
        if (isDefault(activity)) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roles = activity.getSystemService(RoleManager::class.java) ?: return false
            if (!roles.isRoleAvailable(RoleManager.ROLE_HOME) || roles.isRoleHeld(RoleManager.ROLE_HOME)) return false
            launcher.launch(roles.createRequestRoleIntent(RoleManager.ROLE_HOME))
            return true
        }
        launcher.launch(Intent(Settings.ACTION_HOME_SETTINGS))
        return true
    }
}
