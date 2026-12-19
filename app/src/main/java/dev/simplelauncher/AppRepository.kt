package dev.simplelauncher

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.content.res.Configuration
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.annotation.RequiresApi
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.os.UserManager
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

class AppEntry(
    val label: String,
    val component: ComponentName,
    val user: UserHandle,
    internal val info: LauncherActivityInfo,
    /**
     * Changes whenever the icon may have: the app was updated (a new install directory), or
     * the icon style or its colours changed. Icons are cached and shown under this key.
     */
    val iconKey: String = component.flattenToString(),
) {
    val key: String = "${component.flattenToString()}#${user.hashCode()}"

    /** Lowercased, accent-free label, for sorting. */
    val searchKey: String = normalize(label)

    /** What the search matches against (see [SearchKey]). */
    val search: SearchKey by lazy { SearchKey(label, component.packageName) }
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
            .map { (info, user) ->
                AppEntry(
                    info.label.toString(), info.componentName, user, info,
                    iconKey = "${info.componentName.flattenToString()}#${user.hashCode()}|${info.applicationInfo.sourceDir}|$iconStyle",
                )
            }
            .sortedBy { it.searchKey }
    }

    private val icons = LruCache<String, ImageBitmap>(600)

    /**
     * Themed icons (Android 13+): apps that ship a single-colour version of their icon are
     * drawn in two tones of the wallpaper's colours, like Pixel Launcher's "Themed icons".
     * Apps without one keep their own icon.
     */
    private var themed = false
    private var themeColors = 0 to 0
    private var iconStyle = "plain"

    /**
     * Sets the icon style; true if it changed (then the apps must be reloaded, so every icon
     * gets a new key and is drawn again). Called on every return, so a new wallpaper or a
     * switch between light and dark is picked up too.
     */
    fun setThemed(on: Boolean): Boolean {
        val use = on && Build.VERSION.SDK_INT >= 33
        // The colours count even with themed icons off: the favourite always uses them.
        val colors = if (Build.VERSION.SDK_INT >= 33) themedColors() else 0 to 0
        val style = "${if (use) "themed" else "plain"}-${colors.first}-${colors.second}"
        if (style == iconStyle) return false
        themed = use
        themeColors = colors
        iconStyle = style
        icons.evictAll()
        return true
    }

    /** Pixel Launcher's tones: a light accent background with a dark symbol, the reverse when dark. */
    @RequiresApi(31)
    private fun themedColors(): Pair<Int, Int> {
        val night = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        return if (night) {
            context.getColor(android.R.color.system_neutral1_800) to context.getColor(android.R.color.system_accent1_100)
        } else {
            context.getColor(android.R.color.system_accent1_100) to context.getColor(android.R.color.system_neutral2_700)
        }
    }

    /** Icon size used everywhere: 40dp, matching IconSize in the UI. */
    val iconSizePx: Int = (40 * context.resources.displayMetrics.density).toInt()

    /** The icon if already loaded, so a row can show it on its very first frame. */
    fun cachedIcon(app: AppEntry, themedAlways: Boolean = false): ImageBitmap? = icons.get(cacheKey(app, themedAlways))

    private fun cacheKey(app: AppEntry, themedAlways: Boolean) =
        if (themedAlways && !themed) "${app.iconKey}|themed" else app.iconKey

    /** The app's icon (with work-profile badge), loaded off the main thread and cached. */
    fun icon(app: AppEntry, sizePx: Int, themedAlways: Boolean = false): ImageBitmap? {
        val key = cacheKey(app, themedAlways)
        icons.get(key)?.let { return it }
        val density = context.resources.displayMetrics.densityDpi
        val bitmap = runCatching {
            val drawable = (if (themed || themedAlways) themedIcon(app, density) else null) ?: app.info.getBadgedIcon(density)
            drawable.toBitmap(sizePx, sizePx).asImageBitmap()
        }.getOrNull() ?: return null
        icons.put(key, bitmap)
        return bitmap
    }

    /**
     * The favourite on the home screen: only the app's themed symbol, drawn white so the bubble can
     * tint it in the search bar's icon colour. Without its own background disc it sits on the bubble
     * itself, so the two never clash. Null when the app has no themed icon.
     */
    fun cachedGlyph(app: AppEntry): ImageBitmap? = icons.get("${app.iconKey}|glyph")

    fun glyph(app: AppEntry, sizePx: Int): ImageBitmap? {
        val key = "${app.iconKey}|glyph"
        icons.get(key)?.let { return it }
        if (Build.VERSION.SDK_INT < 33) return null
        val bitmap = runCatching {
            val density = context.resources.displayMetrics.densityDpi
            val mono = (app.info.getIcon(density) as? AdaptiveIconDrawable)?.monochrome ?: return null
            // Drawn like an adaptive icon's layer: 108 units across, of which the middle 72 show.
            val out = android.graphics.Bitmap.createBitmap(sizePx, sizePx, android.graphics.Bitmap.Config.ARGB_8888)
            val inset = sizePx * 18 / 72
            mono.mutate().apply {
                setTint(android.graphics.Color.WHITE)
                setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
                draw(android.graphics.Canvas(out))
            }
            // Some apps ship a "monochrome" layer that is a filled square; tinted, that would be a
            // plain dot. Only a real symbol (mostly see-through) is used as a glyph.
            val px = IntArray(sizePx * sizePx).also { out.getPixels(it, 0, sizePx, 0, 0, sizePx, sizePx) }
            val covered = px.count { (it ushr 24) > 32 }.toFloat() / px.size
            if (covered > 0.6f) return null
            out.asImageBitmap()
        }.getOrNull() ?: return null
        icons.put(key, bitmap)
        return bitmap
    }

    /** The app's single-colour icon on the theme's background, or null if it has none. */
    private fun themedIcon(app: AppEntry, density: Int): Drawable? {
        if (Build.VERSION.SDK_INT < 33) return null
        val mono = (app.info.getIcon(density) as? AdaptiveIconDrawable)?.monochrome ?: return null
        val (background, symbol) = themeColors
        mono.mutate().setTint(symbol)
        val icon = AdaptiveIconDrawable(ColorDrawable(background), mono)
        return context.packageManager.getUserBadgedIcon(icon, app.user)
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
     * A shortcut's icon for the app menu, as the Pixel launcher shows it: the whole icon in the
     * system's icon shape (the app's coloured disc with its symbol), at [sizePx].
     */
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
 *
 * [learned] is how strongly each app was picked before for this query (see [PickMemory]):
 * an app you've chosen a couple of times comes first, and otherwise it breaks ties.
 */
fun searchApps(
    apps: List<AppEntry>,
    query: String,
    limit: Int = 30,
    learned: (query: String, app: AppEntry) -> Float = { _, _ -> 0f },
): List<AppEntry> {
    val q = normalizeQuery(query.trim())
    if (q.isEmpty()) return emptyList()
    return apps
        .mapNotNull { app ->
            app.search.score(q)?.let { score ->
                val weight = learned(q, app)
                Triple(app, if (weight >= PickMemory.LEARNED) -1 else score, weight)
            }
        }
        .sortedWith(compareBy({ it.second }, { -it.third }, { it.first.searchKey }))
        .take(limit)
        .map { it.first }
}
