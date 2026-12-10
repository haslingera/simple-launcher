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

    /**
     * Milliseconds in the foreground today, or null without usage access. Counted like Digital
     * Wellbeing: from midnight (an app already open at midnight counts from then), per app while
     * any of its activities is in front, not while the screen is off or locked, and not for
     * home screens (this launcher or any other) or the system UI.
     */
    fun todayMillis(): Long? {
        if (!hasAccess()) return null
        val usm = context.getSystemService(UsageStatsManager::class.java) ?: return null
        val now = System.currentTimeMillis()
        val midnight = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        // Start a few hours early, so apps opened before midnight and still open are seen.
        val events = usm.queryEvents(midnight - 6 * 60 * 60 * 1000L, now)
        val event = UsageEvents.Event()
        val ignored = homePackages() + setOf(context.packageName, "com.android.systemui")

        // Per app: which of its activities are in front, and since when the app has been.
        val inFront = HashMap<String, MutableSet<String>>()
        val since = HashMap<String, Long>()
        var total = 0L
        fun add(from: Long, to: Long) {
            val start = maxOf(from, midnight)
            if (to > start) total += to - start
        }
        fun closeAll(at: Long) {
            since.values.forEach { add(it, at) }
            since.clear()
            inFront.clear()
        }
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val activity = event.className ?: ""
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> {
                    if (pkg in ignored) continue
                    val set = inFront.getOrPut(pkg) { mutableSetOf() }
                    if (set.isEmpty()) since[pkg] = event.timeStamp
                    set += activity
                }
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> {
                    val set = inFront[pkg] ?: continue
                    set -= activity
                    if (set.isEmpty()) {
                        inFront.remove(pkg)
                        since.remove(pkg)?.let { add(it, event.timeStamp) }
                    }
                }
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN ->
                    closeAll(event.timeStamp)
            }
        }
        closeAll(now)
        return total
    }

    /** Every installed home screen app (none of them counts as screen time). */
    private fun homePackages(): Set<String> {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return runCatching {
            context.packageManager.queryIntentActivities(home, 0).map { it.activityInfo.packageName }.toSet()
        }.getOrDefault(emptySet())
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
