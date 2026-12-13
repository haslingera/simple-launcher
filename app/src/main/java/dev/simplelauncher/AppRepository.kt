package dev.simplelauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import java.text.Normalizer
import java.util.Locale

/** How the favourite's tile shows its app. */
sealed interface TileIcon {
    /** The app's themed (single-colour) icon as an alpha mask, for tinting with the palette. */
    class Themed(val mask: ImageBitmap) : TileIcon
    /** No themed icon: the adaptive icon's own layers, filling the whole tile. */
    class FullBleed(val image: ImageBitmap) : TileIcon
    /** An old-style icon with no layers: shown as it is, inside the tile. */
    class Plain(val image: ImageBitmap) : TileIcon
}

class AppEntry(
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    internal val info: LauncherActivityInfo,
) {
    val key: String = "${component.flattenToString()}#${user.hashCode()}"

    /** Lowercased, accent-free label used for matching. */
    val searchKey: String = normalize(label)
}

/** One of an app's shortcuts (e.g. "New message"), for its long-press menu. */
class AppShortcut(val label: String, internal val info: ShortcutInfo) {
    val key: String = "${info.`package`}/${info.id}"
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
            .map { (info, user) -> AppEntry(info.label.toString(), info.componentName, user, info) }
            .sortedBy { it.searchKey }
    }

    private val icons = LruCache<String, ImageBitmap>(600)

    /** Icon size used everywhere: 40dp, matching IconSize in the UI. */
    val iconSizePx: Int = (40 * context.resources.displayMetrics.density).toInt()

    /** The icon if already loaded, so a row can show it on its very first frame. */
    fun cachedIcon(app: AppEntry): ImageBitmap? = icons.get(app.key)

    /** The app's icon (with work-profile badge), loaded off the main thread and cached. */
    fun icon(app: AppEntry, sizePx: Int): ImageBitmap? {
        icons.get(app.key)?.let { return it }
        val density = context.resources.displayMetrics.densityDpi
        val bitmap = runCatching {
            app.info.getBadgedIcon(density).toBitmap(sizePx, sizePx).asImageBitmap()
        }.getOrNull() ?: return null
        icons.put(app.key, bitmap)
        return bitmap
    }

    /**
     * The favourite's tile: the app's themed icon where it has one (Android 13+), else its
     * adaptive icon's layers drawn edge to edge, else the plain icon. [sizePx] is the tile's size.
     */
    fun tileIcon(app: AppEntry, sizePx: Int): TileIcon? {
        val icon = runCatching { app.info.getIcon(context.resources.displayMetrics.densityDpi) }.getOrNull() ?: return null
        if (icon is AdaptiveIconDrawable) {
            if (Build.VERSION.SDK_INT >= 33) icon.monochrome?.let { return TileIcon.Themed(drawLayers(sizePx, it)) }
            return TileIcon.FullBleed(drawLayers(sizePx, icon.background, icon.foreground))
        }
        return runCatching { TileIcon.Plain(icon.toBitmap(sizePx, sizePx).asImageBitmap()) }.getOrNull()
    }

    /** Adaptive icon layers are 108 units with the visible icon in the middle 72: that part fills the tile. */
    private fun drawLayers(sizePx: Int, vararg layers: Drawable?): ImageBitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val inset = sizePx / 4
        for (layer in layers) {
            layer ?: continue
            layer.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
            layer.draw(canvas)
        }
        return bitmap.asImageBitmap()
    }

    fun launch(app: AppEntry): Boolean = runCatching {
        launcherApps.startMainActivity(app.component, app.user, null, null)
    }.isSuccess

    fun openAppInfo(app: AppEntry) {
        launcherApps.startAppDetailsActivity(app.component, app.user, null, null)
    }

    /**
     * The app's own shortcuts (static ones from its manifest first, then dynamic ones), as the
     * long-press menu of other launchers shows them. Only a default launcher may read them.
     */
    fun shortcuts(app: AppEntry, max: Int = 4): List<AppShortcut> = runCatching {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(app.component.packageName)
            .setActivity(app.component)
            .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC)
        launcherApps.getShortcuts(query, app.user).orEmpty()
            .filter { it.isEnabled }
            .sortedWith(compareBy<ShortcutInfo>({ it.isDynamic }, { it.rank }))
            .take(max)
            .map { AppShortcut((it.shortLabel ?: it.longLabel ?: "").toString(), it) }
    }.getOrDefault(emptyList())

    fun shortcutIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? = runCatching {
        val density = context.resources.displayMetrics.densityDpi
        launcherApps.getShortcutIconDrawable(shortcut.info, density)?.toBitmap(sizePx, sizePx)?.asImageBitmap()
    }.getOrNull()

    fun startShortcut(shortcut: AppShortcut): Boolean = runCatching {
        launcherApps.startShortcut(shortcut.info, null, null)
    }.isSuccess

    /** System apps can't be uninstalled (at most their updates removed, in App info). */
    fun canUninstall(app: AppEntry): Boolean =
        app.info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM == 0

    /** The system's own "Uninstall this app?" dialog. */
    fun uninstall(app: AppEntry) {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_DELETE, Uri.fromParts("package", app.component.packageName, null))
                    .putExtra(Intent.EXTRA_USER, app.user)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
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
fun searchApps(apps: List<AppEntry>, query: String, limit: Int = 30): List<AppEntry> {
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
