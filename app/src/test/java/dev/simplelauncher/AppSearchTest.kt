package dev.simplelauncher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class AppSearchTest {
    private fun score(label: String, query: String, pkg: String = "") =
        SearchKey(label, pkg).score(normalizeQuery(query))

    @Test fun symbolsAndSpacesAreIgnored() {
        assertEquals(0, score("E*TRADE", "etrade"))
        assertEquals(1, score("E*TRADE: Invest. Trade. Save.", "etrade"))
        assertEquals(1, score("E*TRADE", "e*tr"))
        assertEquals(0, score("WhatsApp", "whats app"))
        assertEquals(1, score("Wi-Fi Analyzer", "wifi"))
        assertEquals(0, score("AT&T", "att"))
    }

    @Test fun wordStartsIncludingCapitals() {
        assertEquals(2, score("YouTube", "tube"))
        assertEquals(2, score("Google Maps", "maps"))
        assertEquals(2, score("WhatsApp", "app"))
    }

    @Test fun initials() {
        assertEquals(3, score("YouTube", "yt"))
        assertEquals(3, score("Google Maps", "gm"))
    }

    @Test fun accentsAndCase() {
        assertEquals(0, score("Météo", "METEO"))
        assertEquals(1, score("Café Bazaar", "cafe"))
    }

    @Test fun contains() {
        assertEquals(4, score("Snapchat", "chat"))
        assertNull(score("Snapchat", "at"))
    }

    @Test fun smallTypos() {
        assertEquals(5, score("Spotify", "spotfy"))
        assertEquals(5, score("Instagram", "instagarm"))
        assertEquals(5, score("Google Maps", "mpas"))
        assertNull(score("Spotify", "spt"))
        assertNull(score("Calendar", "camera"))
    }

    @Test fun packageNameAsLastResort() {
        assertEquals(6, score("Invest", "etrade", "com.etrade.mobilepro.activity"))
        assertNull(score("Invest", "com", "com.etrade.mobilepro.activity"))
    }

    @Test fun ranking() {
        val labels = listOf("Calendar", "Calculator", "Google Calendar", "Recall")
        val ranked = labels.sortedBy { score(it, "cal") ?: 99 }
        assertEquals(listOf("Calendar", "Calculator", "Google Calendar", "Recall"), ranked)
        assertNotNull(score("Recall", "cal"))
    }
}
