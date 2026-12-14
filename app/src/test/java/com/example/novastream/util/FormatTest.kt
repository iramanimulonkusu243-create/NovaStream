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

    @Test
    fun compteurSansDecimaleNulle() {
        assertEquals("999", formatCount(999, Locale.FRANCE))
        assertEquals("1 k", formatCount(1_000, Locale.FRANCE))
        assertEquals("149 k", formatCount(149_000, Locale.FRANCE))
        assertEquals("1,2 k", formatCount(1_234, Locale.FRANCE))
        assertEquals("2,5 M", formatCount(2_500_000, Locale.FRANCE))
        assertEquals("3 M", formatCount(3_000_000, Locale.FRANCE))
        assertEquals("1,5 Md", formatCount(1_500_000_000, Locale.FRANCE))
        assertEquals("1.2 k", formatCount(1_234, Locale.US))
        assertEquals("0", formatCount(0, Locale.FRANCE))
    }

    @Test
    fun dateIsoEnMillisecondes() {
        assertEquals(0L, parseIsoInstantMillis("1970-01-01T00:00:00Z"))
        assertEquals(1_767_323_045_000L, parseIsoInstantMillis("2026-01-02T03:04:05Z"))
        assertEquals(1_709_251_199_000L, parseIsoInstantMillis("2024-02-29T23:59:59Z")) // année bissextile
    }

    @Test
    fun dateIsoAvecFractionEtDecalage() {
        assertEquals(1_767_323_045_000L, parseIsoInstantMillis("2026-01-02T03:04:05.678Z"))
        assertEquals(1_767_319_445_000L, parseIsoInstantMillis("2026-01-02T03:04:05+01:00"))
        assertEquals(1_767_342_845_000L, parseIsoInstantMillis("2026-01-02T03:04:05-05:30"))
    }

    @Test
    fun dateIsoIllisibleDonneNull() {
        listOf("", "   ", "pas une date", "2026-01-02", "2026-01-02 03:04:05", "2026-02-30T00:00:00Z", "2026-13-01T00:00:00Z", "2026-01-02T25:00:00Z")
            .forEach { assertNull("devrait être illisible : $it", parseIsoInstantMillis(it)) }
    }

    private val now = parseIsoInstantMillis("2026-12-13T12:00:00Z")!!

    @Test
    fun ageALInstant() {
        assertEquals(VideoAge(AgeUnit.NOW, 0), videoAge("2026-12-13T11:59:30Z", now))
        assertEquals(VideoAge(AgeUnit.NOW, 0), videoAge("2026-12-13T12:00:00Z", now))
    }

    @Test
    fun ageEnMinutesHeuresEtJours() {
        assertEquals(VideoAge(AgeUnit.MINUTES, 1), videoAge("2026-12-13T11:59:00Z", now))
        assertEquals(VideoAge(AgeUnit.MINUTES, 59), videoAge("2026-12-13T11:01:00Z", now))
        assertEquals(VideoAge(AgeUnit.HOURS, 1), videoAge("2026-12-13T11:00:00Z", now))
        assertEquals(VideoAge(AgeUnit.HOURS, 23), videoAge("2026-12-12T13:00:00Z", now))
        assertEquals(VideoAge(AgeUnit.DAYS, 1), videoAge("2026-12-12T12:00:00Z", now))
        assertEquals(VideoAge(AgeUnit.DAYS, 6), videoAge("2026-12-07T12:00:00Z", now))
    }

    @Test
    fun ageEnSemainesMoisEtAns() {
        assertEquals(VideoAge(AgeUnit.WEEKS, 1), videoAge("2026-12-06T12:00:00Z", now)) // 7 jours
        assertEquals(VideoAge(AgeUnit.WEEKS, 4), videoAge("2026-11-15T12:00:00Z", now)) // 28 jours
        assertEquals(VideoAge(AgeUnit.MONTHS, 1), videoAge("2026-11-13T12:00:00Z", now)) // 30 jours
        assertEquals(VideoAge(AgeUnit.MONTHS, 12), videoAge("2025-12-14T12:00:00Z", now)) // 364 jours
        assertEquals(VideoAge(AgeUnit.YEARS, 1), videoAge("2025-12-13T12:00:00Z", now)) // 365 jours
        assertEquals(VideoAge(AgeUnit.YEARS, 3), videoAge("2023-12-13T12:00:00Z", now))
    }

    @Test
    fun ageIllisibleOuDansLeFutur() {
        assertNull(videoAge("", now))
        assertNull(videoAge("hier", now))
        // Horloge du téléphone en retard : on affiche « à l'instant » plutôt qu'un âge négatif.
        assertEquals(VideoAge(AgeUnit.NOW, 0), videoAge("2026-12-14T12:00:00Z", now))
    }
}
