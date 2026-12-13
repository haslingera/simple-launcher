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

    /**
     * A shortcut's icon for the app menu. Apps give shortcut icons as a small symbol in the
     * middle of a plain disc (as an adaptive icon, or already drawn into a bitmap). Drawn as is,
     * the symbol comes out far smaller than the menu's other 24dp icons, on a disc the menu
     * doesn't need. So the disc is taken out and the symbol is cropped to fill the icon size.
     */
    fun shortcutIcon(shortcut: AppShortcut, sizePx: Int): ImageBitmap? = runCatching {
        val density = context.resources.displayMetrics.densityDpi
        val icon = launcherApps.getShortcutIconDrawable(shortcut.info, density) ?: return@runCatching null
        val work = sizePx * 3
        val full = Bitmap.createBitmap(work, work, Bitmap.Config.ARGB_8888)
        if (icon is AdaptiveIconDrawable) {
            // The visible icon is the middle 72 of the layers' 108 units.
            val inset = work / 4
            for (layer in listOf(icon.background, icon.foreground)) {
                layer?.setBounds(-inset, -inset, work + inset, work + inset)
                layer?.draw(Canvas(full))
            }
        } else {
            icon.setBounds(0, 0, work, work)
            icon.draw(Canvas(full))
        }
        symbolOnly(full, sizePx).asImageBitmap()
    }.getOrNull()

    /** Removes a plain plate behind a symbol (its most common colour) and crops to the symbol. */
    private fun symbolOnly(src: Bitmap, sizePx: Int): Bitmap {
        val w = src.width
        val px = IntArray(w * w).also { src.getPixels(it, 0, w, 0, 0, w, w) }
        // The plate: the most common opaque colour, if it covers a good part of the icon.
        val counts = HashMap<Int, Int>()
        var opaque = 0
        for (c in px) if (c ushr 24 > 200) { opaque++; val k = c and 0xF0F0F0; counts[k] = (counts[k] ?: 0) + 1 }
        val top = counts.maxByOrNull { it.value }
        if (top != null && top.value > opaque * 0.35f) {
            val pr = top.key shr 16 and 0xFF; val pg = top.key shr 8 and 0xFF; val pb = top.key and 0xFF
            for (i in px.indices) {
                val c = px[i]
                val d = maxOf(kotlin.math.abs((c shr 16 and 0xFF) - pr), kotlin.math.abs((c shr 8 and 0xFF) - pg), kotlin.math.abs((c and 0xFF) - pb))
                // Fade out plate-coloured pixels (with a soft ramp for anti-aliased edges).
                val keep = ((d - 24) / 40f).coerceIn(0f, 1f)
                px[i] = ((c ushr 24) * keep).toInt() shl 24 or (c and 0xFFFFFF)
            }
        }
        var l = w; var t = w; var r = -1; var b = -1
        for (y in 0 until w) for (x in 0 until w) if (px[y * w + x] ushr 24 > 24) {
            if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y
        }
        val clean = Bitmap.createBitmap(px, w, w, Bitmap.Config.ARGB_8888)
        if (r < 0) return Bitmap.createScaledBitmap(clean, sizePx, sizePx, true)
        // A square around the symbol, centred, with a little room so it isn't edge to edge.
        val side = ((maxOf(r - l, b - t) + 1) * 1.1f).toInt().coerceAtMost(w)
        val cx = (l + r) / 2; val cy = (t + b) / 2
        val x0 = (cx - side / 2).coerceIn(0, w - side); val y0 = (cy - side / 2).coerceIn(0, w - side)
        return Bitmap.createScaledBitmap(Bitmap.createBitmap(clean, x0, y0, side, side), sizePx, sizePx, true)
    }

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
