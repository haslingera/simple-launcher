package dev.simplelauncher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import java.net.URLEncoder

/** Web search engines the user can pick from; the query is appended to [searchUrl]. */
enum class SearchEngine(val label: String, val searchUrl: String) {
    Google("Google", "https://www.google.com/search?q="),
    DuckDuckGo("DuckDuckGo", "https://duckduckgo.com/?q="),
    Bing("Bing", "https://www.bing.com/search?q="),
    Ecosia("Ecosia", "https://www.ecosia.org/search?q="),
    Brave("Brave Search", "https://search.brave.com/search?q="),
    Startpage("Startpage", "https://www.startpage.com/do/search?q="),
}

/**
 * Opens [query] on [engine] in the default browser. The browser is targeted directly, so a
 * search page isn't intercepted by an app that claims the engine's links (e.g. the Google app).
 */
fun searchWeb(context: Context, engine: SearchEngine, query: String): Boolean {
    val uri = Uri.parse(engine.searchUrl + URLEncoder.encode(query, "UTF-8"))
    val intent = Intent(Intent.ACTION_VIEW, uri)
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    val browser = context.packageManager
        .resolveActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://")), PackageManager.MATCH_DEFAULT_ONLY)
        ?.activityInfo?.packageName
    // "android" means no default browser is set (the system chooser); let Android ask then.
    if (browser != null && browser != "android") intent.setPackage(browser)
    return runCatching { context.startActivity(intent) }.isSuccess ||
        runCatching { context.startActivity(intent.setPackage(null)) }.isSuccess
}
