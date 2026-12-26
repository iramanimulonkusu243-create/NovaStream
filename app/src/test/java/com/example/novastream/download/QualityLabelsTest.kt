package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class QualityLabelsTest {
    @Test
    fun laHauteurEstDevineeDuLibelle() {
        assertEquals(720, heightFromLabel("720p"))
        assertEquals(1080, heightFromLabel("1080P"))
        assertEquals(1080, heightFromLabel("1920x1080"))
        assertEquals(1080, heightFromLabel("1080x1920"))
        assertEquals(720, heightFromLabel("HD 720p"))
        assertEquals(720, heightFromLabel("HD"))
        assertEquals(2160, heightFromLabel("4K"))
        assertEquals(1080, heightFromLabel("FHD"))
        assertEquals(480, heightFromLabel("SD"))
        assertEquals(360, heightFromLabel("360"))
    }

    @Test
    fun unLibelleSansHauteurDonneZero() {
        assertEquals(0, heightFromLabel("Original"))
        assertEquals(0, heightFromLabel(""))
        assertEquals(0, heightFromLabel("12345"))
        assertEquals(0, heightFromLabel("x264"))
    }

    @Test
    fun laHauteurPeutVenirDeLAdresse() {
        assertEquals(720, heightFromUrl("https://a.com/media/film_720p.mp4?x=1080p"))
        assertEquals(1080, heightFromUrl("https://a.com/a-1080p.webm"))
        assertEquals(0, heightFromUrl("https://a.com/720/a.mp4"))
        assertEquals(0, heightFromUrl("https://a.com/a.mp4"))
    }

    @Test
    fun lEtiquetteDeQualiteSuitLaFeuilleDeReference() {
        assertEquals("144P", qualityLabel(144))
        assertEquals("480P", qualityLabel(480))
        assertEquals("720P HD", qualityLabel(720))
        assertEquals("1080P HD", qualityLabel(1080))
        assertEquals("", qualityLabel(0))
    }

    @Test
    fun lEtiquetteAfficheeDependDuTypeDeFichier() {
        assertEquals("720P HD", displayQuality(FileKind.VIDEO, "720p", "https://a.com/v.mp4"))
        assertEquals("480P", displayQuality(FileKind.VIDEO, "", "https://a.com/x_480p.mp4"))
        assertEquals("Haute qualité", displayQuality(FileKind.VIDEO, "Haute qualité", "https://a.com/v.mp4"))
        assertEquals("1200 px", displayQuality(FileKind.IMAGE, "1200w", "https://a.com/i.jpg"))
        assertEquals("Original", displayQuality(FileKind.IMAGE, "Original", "https://a.com/i.jpg"))
        assertEquals("128 kbps", displayQuality(FileKind.AUDIO, " 128   kbps ", "https://a.com/a.mp3"))
        assertEquals("", displayQuality(FileKind.DOCUMENT, "", "https://a.com/d.pdf"))
    }

    @Test
    fun lesVersionsSeClassentDeLaPlusBasseALaPlusHaute() {
        val sorted = listOf("1080p", "144p", "720p", "360p").sortedBy { qualityOrder(it) }
        assertEquals(listOf("144p", "360p", "720p", "1080p"), sorted)
    }

    @Test
    fun uneTailleSAffichePourLesTests() {
        assertEquals("0 o", plainSize(0))
        assertEquals("999 o", plainSize(999))
        assertEquals("1,00 ko", plainSize(1000, Locale.FRANCE))
        assertEquals("5,80 Mo", plainSize(5_800_000, Locale.FRANCE))
        assertEquals("5.80 Mo", plainSize(5_800_000, Locale.US))
        assertEquals("", plainSize(-1))
        assertTrue(plainSize(3_000_000_000L).endsWith("Go"))
    }
}
