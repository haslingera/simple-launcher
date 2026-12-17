package dev.simplelauncher

import java.text.Normalizer
import java.util.Locale

/**
 * Everything the search compares an app against, worked out once per app.
 *
 * Matching ignores case, accents, spaces and symbols ("etrade" finds E*TRADE, "whats app" finds
 * WhatsApp), knows where words start, also inside one word ("tube" and "yt" find YouTube),
 * forgives a small typo once you've typed a few letters ("spotfy" finds Spotify), and falls
 * back to the app's package name (so an app is found by its brand even if its label differs).
 */
class SearchKey(label: String, packageName: String = "") {
    /** Letters and digits only: "e*trade: invest" -> "etradeinvest". */
    val compact: String

    /** Where each word starts in [compact]. */
    private val wordStarts: List<Int>

    /** First letter of every word: "Google Maps" -> "gm", "YouTube" -> "yt". */
    val initials: String

    /** Meaningful parts of the package name: "com.etrade.mobilepro.activity" -> [etrade, mobilepro, activity]. */
    private val packageParts: List<String>

    init {
        val words = words(label)
        compact = words.joinToString("")
        wordStarts = words.runningFold(0) { at, w -> at + w.length }.dropLast(1)
        initials = words.joinToString("") { it.take(1) }
        packageParts = packageName.split('.', '_')
            .map { normalize(it).filter(Char::isLetterOrDigit) }
            .filter { it.length >= 3 && it !in PACKAGE_NOISE }
    }

    /** How well [query] (already normalized, see [normalizeQuery]) matches: lower is better, null is no match. */
    fun score(query: String): Int? {
        if (query.isEmpty()) return null
        return when {
            compact == query -> 0
            compact.startsWith(query) -> 1
            wordStarts.any { compact.startsWith(query, it) } -> 2
            query.length >= 2 && initials.startsWith(query) -> 3
            query.length >= 3 && compact.contains(query) -> 4
            typoMatch(query) -> 5
            query.length >= 3 && packageParts.any { it.startsWith(query) } -> 6
            else -> null
        }
    }

    /** A word start within 1 typo (4-6 letters typed) or 2 (7 and more). */
    private fun typoMatch(q: String): Boolean {
        val allowed = when {
            q.length >= 7 -> 2
            q.length >= 4 -> 1
            else -> return false
        }
        return wordStarts.any { start -> prefixDistance(q, compact, start, allowed) <= allowed }
    }

    companion object {
        private val PACKAGE_NOISE = setOf(
            "com", "org", "net", "app", "apps", "android", "mobile", "client", "main",
            "activity", "launcher", "release", "prod", "free", "lite",
        )
    }
}

/** The query as the search compares it: lowercase, no accents, letters and digits only. */
fun normalizeQuery(query: String): String = normalize(query).filter(Char::isLetterOrDigit)

/**
 * Splits a label into lowercase, accent-free words: at spaces and symbols, and where a capital
 * letter or a number starts inside a word ("WhatsApp" -> whats, app; "Fit2Go" -> fit, 2, go).
 */
private fun words(label: String): List<String> =
    label.split(Regex("[^\\p{L}\\p{N}]+"))
        .flatMap { it.split(Regex("(?<=\\p{Ll})(?=\\p{Lu})|(?<=\\p{L})(?=\\p{N})|(?<=\\p{N})(?=\\p{L})")) }
        .map { normalize(it) }
        .filter { it.isNotEmpty() }

private val diacritics = Regex("\\p{Mn}+")

internal fun normalize(s: String): String =
    Normalizer.normalize(s, Normalizer.Form.NFD).replace(diacritics, "").lowercase(Locale.ROOT)

/**
 * The fewest edits (insert, delete, change, or swap two neighbours) that turn [q] into some
 * prefix of [text] starting at [from], stopping early once it's sure to be more than [max].
 */
internal fun prefixDistance(q: String, text: String, from: Int, max: Int): Int {
    val t = text.substring(from, minOf(text.length, from + q.length + max))
    val n = q.length
    val m = t.length
    // d[i][j]: edits between q's first i letters and t's first j letters.
    val d = Array(n + 1) { IntArray(m + 1) }
    for (i in 0..n) d[i][0] = i
    for (j in 0..m) d[0][j] = j
    for (i in 1..n) {
        var rowMin = Int.MAX_VALUE
        for (j in 1..m) {
            val cost = if (q[i - 1] == t[j - 1]) 0 else 1
            var v = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
            if (i > 1 && j > 1 && q[i - 1] == t[j - 2] && q[i - 2] == t[j - 1]) v = minOf(v, d[i - 2][j - 2] + 1)
            d[i][j] = v
            rowMin = minOf(rowMin, v)
        }
        if (m > 0 && rowMin > max) return max + 1
    }
    return d[n].minOrNull() ?: n
}
