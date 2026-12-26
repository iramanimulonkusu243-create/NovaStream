package com.example.novastream.youtube

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedFreshnessTest {
    private val now = 1_800_000_000_000L

    @Test
    fun lAccueilSeRenouvelleApresUneHeure() {
        assertEquals(60L * 60 * 1000, FEED_MAX_AGE_MS)
        assertFalse(isStale(now - 59 * 60_000L, now))
        assertTrue(isStale(now - 60 * 60_000L, now))
        assertTrue(isStale(now - 3 * HOUR_MS, now))
    }

    @Test
    fun uneListeInconnueOuDateeDansLeFuturEstPerimee() {
        assertTrue(isStale(0L, now))
        assertTrue(isStale(-5L, now))
        assertTrue("horloge reculée", isStale(now + 1, now))
    }

    @Test
    fun uneListeToutJusteEnregistreeEstFraiche() {
        assertFalse(isStale(now, now))
    }
}
