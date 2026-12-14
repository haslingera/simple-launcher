package dev.simplelauncher

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import java.util.Locale

/**
 * The app's own language. On Android 13+ this is the system's per-app language (also in the
 * phone's Settings › Apps › Simple Launcher › Language); before that, a stored choice applied to
 * every activity's context.
 */
object Language {
    /** Language tags, "" = follow the system. Names are shown in their own language. */
    val options: List<Pair<String, String>> = listOf(
        "" to "",
        "en" to "English",
        "de" to "Deutsch",
        "es" to "Español",
        "fr" to "Français",
        "it" to "Italiano",
        "pt-BR" to "Português (Brasil)",
        "nl" to "Nederlands",
        "pl" to "Polski",
        "tr" to "Türkçe",
        "ja" to "日本語",
        "ko" to "한국어",
        "zh-CN" to "简体中文",
    )

    private fun prefs(context: Context) = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    /** The chosen tag, or "" for the system's language. */
    fun current(context: Context): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(LocaleManager::class.java)?.applicationLocales
                ?.takeIf { !it.isEmpty }?.get(0)?.toLanguageTag()
                ?.let { tag -> options.firstOrNull { it.first.equals(tag, true) }?.first ?: tag.substringBefore('-') }
                .orEmpty()
        } else {
            prefs(context).getString("language", "").orEmpty()
        }

    /** Switches the language; the activity restarts in it. */
    fun set(activity: Activity, tag: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            activity.getSystemService(LocaleManager::class.java)?.applicationLocales =
                if (tag.isEmpty()) LocaleList.getEmptyLocaleList() else LocaleList.forLanguageTags(tag)
        } else {
            prefs(activity).edit().putString("language", tag).commit()
            activity.recreate()
        }
    }

    /** Before Android 13: [base] in the chosen language (also the app-wide default locale). */
    @Suppress("DEPRECATION")
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) return base
        val tag = prefs(base).getString("language", "").orEmpty()
        val locale = if (tag.isEmpty()) android.content.res.Resources.getSystem().configuration.locales[0]
        else Locale.forLanguageTag(tag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply { setLocale(locale) }
        // The application's own resources too (the weather reads its words from them).
        base.applicationContext?.resources?.let { it.updateConfiguration(config, it.displayMetrics) }
        return base.createConfigurationContext(config)
    }
}
