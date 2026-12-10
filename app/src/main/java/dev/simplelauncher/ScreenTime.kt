package dev.simplelauncher

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import java.time.LocalDate
import java.time.ZoneId

/**
 * Today's screen time: how long apps (other than this launcher) were in the foreground since
 * midnight. Needs the user to allow usage access once; there is no runtime prompt for it.
 */
class ScreenTime(private val context: Context) {

    fun hasAccess(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Milliseconds in the foreground today, or null without usage access. */
    fun todayMillis(): Long? {
        if (!hasAccess()) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val now = System.currentTimeMillis()
        val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        val events = usm.queryEvents(midnight, now)
        val event = UsageEvents.Event()
        val openSince = HashMap<String, Long>()
        var total = 0L
        fun closeAll(at: Long) {
            openSince.values.forEach { total += at - it }
            openSince.clear()
        }
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED ->
                    if (pkg != context.packageName) openSince.putIfAbsent(pkg, event.timeStamp)
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED ->
                    openSince.remove(pkg)?.let { total += event.timeStamp - it }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN ->
                    closeAll(event.timeStamp)
            }
        }
        closeAll(now)
        return total
    }

    /** The system page where the user allows usage access for this app. */
    fun openAccessSettings() {
        val withPackage = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, Uri.parse("package:" + context.packageName))
        if (!start(withPackage)) start(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    }

    /** The phone's own screen-time page: Digital Wellbeing (Samsung's on Samsung), else Settings. */
    fun openDashboard() {
        val pm = context.packageManager
        val candidates = listOfNotNull(
            Intent().setComponent(
                ComponentName(WELLBEING, "$WELLBEING.settings.TopLevelSettingsActivity")
            ),
            pm.getLaunchIntentForPackage(WELLBEING),
            pm.getLaunchIntentForPackage(SAMSUNG_WELLBEING),
            Intent(Settings.ACTION_SETTINGS),
        )
        candidates.firstOrNull { start(it) }
    }

    private fun start(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private companion object {
        const val WELLBEING = "com.google.android.apps.wellbeing"
        const val SAMSUNG_WELLBEING = "com.samsung.android.forest"
    }
}
