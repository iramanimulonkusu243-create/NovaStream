package com.example.novastream.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class FormatTest {

    @Test
    fun horlogeAfficheMinutesEtHeures() {
        assertEquals("0:00", formatClock(0))
        assertEquals("1:05", formatClock(65))
        assertEquals("1:01:01", formatClock(3661))
    }

    @Test
    fun horlogeIgnoreLesValeursNegatives() {
        assertEquals("0:00", formatClock(-5))
    }

    @Test
    fun dureeInconnueAfficheDesTirets() {
        assertEquals("--:--", formatDuration(0))
        assertEquals("--:--", formatDuration(-1))
    }

    @Test
    fun dureeConnueAfficheLHorloge() {
        assertEquals("0:59", formatDuration(59))
        assertEquals("10:00", formatDuration(600))
    }

    @Test
    fun vuesSousLeMilleRestentEntieres() {
        assertEquals("999", formatViews(999, Locale.FRANCE))
    }

    @Test
    fun vuesAbregeesEnMilliersMillionsEtMilliards() {
        assertEquals("1,0 k", formatViews(1_000, Locale.FRANCE))
        assertEquals("1,2 k", formatViews(1_234, Locale.FRANCE))
        assertEquals("2,5 M", formatViews(2_500_000, Locale.FRANCE))
        assertEquals("1,5 Md", formatViews(1_500_000_000, Locale.FRANCE))
    }

    @Test
    fun vuesPassentALUniteSuperieureSansAfficherMille() {
        // 999 950 arrondi à une décimale donnerait « 1000,0 k » : on passe directement à « 1,0 M ».
        assertEquals("999,9 k", formatViews(999_949, Locale.FRANCE))
        assertEquals("1,0 M", formatViews(999_950, Locale.FRANCE))
        assertEquals("1,0 Md", formatViews(999_950_000, Locale.FRANCE))
    }

    @Test
    fun vuesSuiventLaLangue() {
        assertEquals("1.2 k", formatViews(1_234, Locale.US))
    }

    @Test
    fun reprisePasProposeeEnDebutDeVideo() {
        assertNull(resumeLabel(0, 100_000))
        assertNull(resumeLabel(4_999, 0))
    }

    @Test
    fun repriseProposeeAPartirDeCinqSecondes() {
        assertEquals("0:05", resumeLabel(5_000, 0))
        assertEquals("12:34", resumeLabel(754_000, 3_600_000))
    }

    @Test
    fun reprisePasProposeeQuandLaVideoEstFinie() {
        assertNull(resumeLabel(3_420_000, 3_600_000)) // 95 %
        assertEquals("56:59", resumeLabel(3_419_999, 3_600_000)) // juste en dessous
    }

    @Test
    fun positionDeDepartReprendOuRepartDeZero() {
        assertEquals(754_000L, startPositionFor(754_000, 3_600_000))
        assertEquals(0L, startPositionFor(3_500_000, 3_600_000))
        assertEquals(0L, startPositionFor(2_000, 3_600_000))
    }

    @Test
    fun identifiantYouTubeValide() {
        assertTrue(isValidVideoId("dQw4w9WgXcQ"))
        assertTrue(isValidVideoId("a-b_c-d_e-f"))
    }

    @Test
    fun identifiantYouTubeInvalide() {
        assertFalse(isValidVideoId("short"))
        assertFalse(isValidVideoId("dQw4w9WgXc!"))
        assertFalse(isValidVideoId("dQw4w9WgXcQa"))
        assertFalse(isValidVideoId(""))
    }
}
