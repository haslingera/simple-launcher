package dev.simplelauncher

import android.content.ComponentName
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import java.text.Normalizer
import java.util.Locale

data class AppEntry(
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
) {
    /** Lowercased, accent-free label used for matching. */
    val searchKey: String = normalize(label)
}

/** Loads launchable apps (including work-profile apps) and watches for installs/removals. */
class AppRepository(private val context: Context) {

    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val userManager = context.getSystemService(UserManager::class.java)

    fun loadApps(): List<AppEntry> {
        val self = context.packageName
        return userManager.userProfiles
            .flatMap { user -> launcherApps.getActivityList(null, user).map { it to user } }
            .filter { (info, _) -> info.applicationInfo.packageName != self }
            .map { (info, user) -> AppEntry(info.label.toString(), info.componentName, user) }
            .sortedBy { it.searchKey }
    }

    fun launch(app: AppEntry) {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }

    fun openAppInfo(app: AppEntry) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    fun watch(onChange: () -> Unit): () -> Unit {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackageAdded(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackageChanged(packageName: String?, user: UserHandle?) = onChange()
            override fun onPackagesAvailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = onChange()
            override fun onPackagesUnavailable(p: Array<out String>?, u: UserHandle?, r: Boolean) = onChange()
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        return { launcherApps.unregisterCallback(callback) }
    }
}

/**
 * Returns apps matching [query], best matches first. An empty query matches nothing,
 * on purpose: there is no app list to scroll through.
 */
fun searchApps(apps: List<AppEntry>, query: String, limit: Int = 6): List<AppEntry> {
    val q = normalize(query.trim())
    if (q.isEmpty()) return emptyList()
    return apps
        .mapNotNull { app -> matchScore(app.searchKey, q)?.let { app to it } }
        .sortedWith(compareBy({ it.second }, { it.first.searchKey }))
        .take(limit)
        .map { it.first }
}

/** Lower is better; null means no match. */
private fun matchScore(label: String, q: String): Int? = when {
    label == q -> 0
    label.startsWith(q) -> 1
    label.split(' ', '-', '_', '.').any { it.startsWith(q) } -> 2
    label.contains(q) -> 3
    initials(label).startsWith(q) -> 4
    else -> null
}

private fun initials(label: String): String =
    label.split(' ', '-', '_', '.').filter { it.isNotEmpty() }.joinToString("") { it.take(1) }

private val diacritics = Regex("\\p{Mn}+")

private fun normalize(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(diacritics, "").lowercase(Locale.getDefault())
