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
import android.graphics.drawable.BitmapDrawable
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

/** A shortcut's icon for the app menu; [tint] means a single-colour mask for the menu to tint. */
class ShortcutIcon(val image: ImageBitmap, val tint: Boolean)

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
     * A shortcut's icon for the app menu. Apps mostly give a small symbol on a plain disc; drawn
     * as is, the symbol comes out far smaller than the menu's other 24dp icons. So the disc is
     * taken out and the symbol enlarged, never beyond the detail its picture has (that only blurs
     * it). A single-colour symbol becomes a mask the menu tints like its own icons, so it stays
     * visible (a white symbol from a coloured disc would vanish on a light menu). Anything else,
     * a contact's photo say, is shown as it is.
     */
    fun shortcutIcon(shortcut: AppShortcut, sizePx: Int): ShortcutIcon? = runCatching {
        val density = context.resources.displayMetrics.densityDpi
        val icon = launcherApps.getShortcutIconDrawable(shortcut.info, density) ?: return@runCatching null
        val layers = (icon as? AdaptiveIconDrawable)?.let { listOfNotNull(it.background, it.foreground) }
        // How many pixels of real detail the visible icon has; null for vectors (sharp at any size).
        val bitmaps = (layers ?: listOf(icon)).filterIsInstance<BitmapDrawable>()
        val detailPx = if (bitmaps.isEmpty()) null else {
            val w = bitmaps.maxOf { it.bitmap.width }
            if (layers != null) w * 72 / 108 else w
        }
        val work = (detailPx ?: sizePx * 3).coerceIn(sizePx / 2, sizePx * 3)
        val full = Bitmap.createBitmap(work, work, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(full)
        if (layers != null) {
            // The visible icon is the middle 72 of the layers' 108 units.
            val inset = work / 4
            layers.forEach { it.setBounds(-inset, -inset, work + inset, work + inset); it.draw(canvas) }
        } else {
            icon.setBounds(0, 0, work, work)
            icon.draw(canvas)
        }
        symbolOnly(full, sizePx, maxUpscale = if (detailPx == null) Float.MAX_VALUE else 1.3f)
            ?: ShortcutIcon(Bitmap.createScaledBitmap(full, sizePx, sizePx, true).asImageBitmap(), tint = false)
    }.getOrNull()

    /**
     * Takes out a plain plate behind a symbol (its most common colour) and fits the symbol to
     * [sizePx], enlarged by at most [maxUpscale]. Null when there is no plate to take out.
     */
    private fun symbolOnly(src: Bitmap, sizePx: Int, maxUpscale: Float): ShortcutIcon? {
        val w = src.width
        val px = IntArray(w * w).also { src.getPixels(it, 0, w, 0, 0, w, w) }
        val counts = HashMap<Int, Int>()
        var opaque = 0
        for (c in px) if (c ushr 24 > 200) { opaque++; val k = c and 0xF0F0F0; counts[k] = (counts[k] ?: 0) + 1 }
        val plate = counts.maxByOrNull { it.value }?.takeIf { it.value > opaque * 0.35f }?.key ?: return null
        val pr = plate shr 16 and 0xFF; val pg = plate shr 8 and 0xFF; val pb = plate and 0xFF
        fun dist(c: Int, r: Int, g: Int, b: Int) =
            maxOf(kotlin.math.abs((c shr 16 and 0xFF) - r), kotlin.math.abs((c shr 8 and 0xFF) - g), kotlin.math.abs((c and 0xFF) - b))
        for (i in px.indices) {
            val c = px[i]
            // Fade out plate-coloured pixels, with a soft ramp for anti-aliased edges.
            val keep = ((dist(c, pr, pg, pb) - 24) / 40f).coerceIn(0f, 1f)
            px[i] = ((c ushr 24) * keep).toInt() shl 24 or (c and 0xFFFFFF)
        }
        var l = w; var t = w; var r = -1; var b = -1
        var n = 0; var sr = 0L; var sg = 0L; var sb = 0L
        for (y in 0 until w) for (x in 0 until w) {
            val c = px[y * w + x]
            if (c ushr 24 > 24) { if (x < l) l = x; if (x > r) r = x; if (y < t) t = y; if (y > b) b = y }
            if (c ushr 24 > 128) { n++; sr += c shr 16 and 0xFF; sg += c shr 8 and 0xFF; sb += c and 0xFF }
        }
        if (r < 0 || n == 0) return null
        // One colour (within a margin) for nearly all of the symbol: a mask to tint.
        val mr = (sr / n).toInt(); val mg = (sg / n).toInt(); val mb = (sb / n).toInt()
        val near = px.count { it ushr 24 > 128 && dist(it, mr, mg, mb) < 70 }
        val tint = near >= n * 0.9f
        if (tint) for (i in px.indices) px[i] = px[i] and 0xFF000000.toInt() or 0xFFFFFF
        val clean = Bitmap.createBitmap(px, w, w, Bitmap.Config.ARGB_8888)
        val side = maxOf(r - l, b - t) + 1
        // The symbol fills about 5/6 of the icon (like the menu's own icons), if its detail allows.
        // (The work bitmap has about one pixel per pixel of the source's detail.)
        val scale = minOf(sizePx * 5f / 6f / side, maxUpscale)
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val dst = android.graphics.RectF(
            sizePx / 2f - side * scale / 2f, sizePx / 2f - side * scale / 2f,
            sizePx / 2f + side * scale / 2f, sizePx / 2f + side * scale / 2f,
        )
        val cx = (l + r) / 2f; val cy = (t + b) / 2f
        val srcRect = android.graphics.Rect(
            (cx - side / 2f).toInt(), (cy - side / 2f).toInt(), (cx + side / 2f).toInt() + 1, (cy + side / 2f).toInt() + 1,
        )
        Canvas(out).drawBitmap(clean, srcRect, dst, android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG))
        return ShortcutIcon(out.asImageBitmap(), tint)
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
