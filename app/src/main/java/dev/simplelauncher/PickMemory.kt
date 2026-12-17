package dev.simplelauncher

import android.content.SharedPreferences
import org.json.JSONObject

/**
 * Learns which app you open for what you typed: open E*TRADE after typing "e" a couple of
 * times, and it comes first for "e". Kept on the phone only.
 *
 * For each typed prefix (up to [MAX_PREFIX] letters, normalized like the search) it keeps a
 * weight per app. Every pick adds 1 to the picked app and lets the others fade a little, so
 * habits that change are followed within a few picks.
 */
class PickMemory(private val prefs: SharedPreferences) {
    private val picks: MutableMap<String, MutableMap<String, Float>> = load()

    /** How strongly [appKey] was picked for [query] (already normalized); 0 if never. */
    fun weight(query: String, appKey: String): Float =
        picks[query.take(MAX_PREFIX)]?.get(appKey) ?: 0f

    /** You opened [appKey] after typing [query] (already normalized). */
    fun record(query: String, appKey: String) {
        if (query.isEmpty()) return
        for (len in 1..minOf(query.length, MAX_PREFIX)) {
            val forPrefix = picks.getOrPut(query.take(len)) { mutableMapOf() }
            forPrefix.replaceAll { _, w -> w * FADE }
            forPrefix[appKey] = (forPrefix[appKey] ?: 0f) + 1f
            forPrefix.entries.removeAll { it.value < 0.2f }
            // Only the few strongest per prefix.
            if (forPrefix.size > PER_PREFIX) {
                forPrefix.entries.sortedBy { it.value }.take(forPrefix.size - PER_PREFIX).forEach { forPrefix.remove(it.key) }
            }
        }
        save()
    }

    /** Whether anything was learned yet. */
    fun isEmpty(): Boolean = picks.isEmpty()

    /** Forget everything learned. */
    fun clear() {
        picks.clear()
        save()
    }

    private fun load(): MutableMap<String, MutableMap<String, Float>> = runCatching {
        val json = JSONObject(prefs.getString(KEY, null) ?: return@runCatching mutableMapOf())
        json.keys().asSequence().associateWithTo(mutableMapOf()) { prefix ->
            val apps = json.getJSONObject(prefix)
            apps.keys().asSequence().associateWithTo(mutableMapOf()) { apps.getDouble(it).toFloat() }
        }
    }.getOrDefault(mutableMapOf())

    private fun save() {
        val json = JSONObject()
        picks.forEach { (prefix, apps) -> json.put(prefix, JSONObject(apps.mapValues { it.value.toDouble() })) }
        prefs.edit().putString(KEY, json.toString()).apply()
    }

    companion object {
        private const val KEY = "learned_picks"
        private const val MAX_PREFIX = 6
        private const val PER_PREFIX = 4
        private const val FADE = 0.85f

        /** From this weight on (about two picks), a learned app comes first. */
        const val LEARNED = 1.5f
    }
}
