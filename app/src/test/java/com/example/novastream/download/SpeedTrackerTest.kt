package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpeedTrackerTest {
    @Test
    fun lePremierReleveNeDonnePasDeVitesse() {
        val tracker = SpeedTracker()
        assertEquals(mapOf(1L to 0L), tracker.observe(mapOf(1L to 0L), 0L))
    }

    @Test
    fun laVitesseSeCalculeEntreDeuxReleves() {
        val tracker = SpeedTracker()
        tracker.observe(mapOf(1L to 0L), 0L)
        assertEquals(1000L, tracker.observe(mapOf(1L to 1000L), 1000L)[1L])
        // 1 000 o/s, puis 2 000 o/s : 0,6 × 1 000 + 0,4 × 2 000 = 1 400.
        assertEquals(1400L, tracker.observe(mapOf(1L to 3000L), 2000L)[1L])
    }

    @Test
    fun laVitesseEstLissee() {
        val tracker = SpeedTracker()
        tracker.observe(mapOf(1L to 0L), 0L)
        tracker.observe(mapOf(1L to 1000L), 1000L)
        // 1 000 o/s puis un relevé à 3 000 o/s : 0,6 × 1 000 + 0,4 × 3 000 = 1 800.
        assertEquals(1800L, tracker.observe(mapOf(1L to 4000L), 2000L)[1L])
    }

    @Test
    fun uneVitesseNegativeRepartDeZero() {
        val tracker = SpeedTracker()
        tracker.observe(mapOf(1L to 5000L), 0L)
        tracker.observe(mapOf(1L to 6000L), 1000L)
        assertEquals(0L, tracker.observe(mapOf(1L to 100L), 2000L)[1L])
        assertEquals(500L, tracker.observe(mapOf(1L to 600L), 3000L)[1L])
    }

    @Test
    fun unTelechargementTermineEstOublie() {
        val tracker = SpeedTracker()
        tracker.observe(mapOf(1L to 0L, 2L to 0L), 0L)
        tracker.observe(mapOf(2L to 500L), 1000L)
        // Le numéro 1 revient : il est traité comme un nouveau.
        assertEquals(0L, tracker.observe(mapOf(1L to 900L, 2L to 900L), 2000L)[1L])
    }

    @Test
    fun deuxReleveAuMemeInstantGardentLaVitesse() {
        val tracker = SpeedTracker()
        tracker.observe(mapOf(1L to 0L), 0L)
        tracker.observe(mapOf(1L to 1000L), 1000L)
        assertEquals(1000L, tracker.observe(mapOf(1L to 1500L), 1000L)[1L])
    }

    @Test
    fun leTempsRestantEstArrondiAuDessus() {
        assertEquals(5L, etaSeconds(5000L, 1000L))
        assertEquals(6L, etaSeconds(5001L, 1000L))
        assertNull(etaSeconds(5000L, 0L))
        assertNull(etaSeconds(0L, 1000L))
        assertNull(etaSeconds(-1L, 1000L))
    }

    @Test
    fun leTempsRestantSAfficheEnMinutesSecondes() {
        assertEquals("00:04", formatEta(4))
        assertEquals("01:05", formatEta(65))
        assertEquals("59:59", formatEta(3599))
        assertEquals("1:02:03", formatEta(3723))
        assertEquals("00:00", formatEta(-5))
    }
}
