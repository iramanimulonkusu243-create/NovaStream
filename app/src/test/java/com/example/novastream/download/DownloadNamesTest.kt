package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadNamesTest {
    @Test
    fun lesAccentsSontGardesEtLesSignesInterditsDisparaissent() {
        assertEquals("Mon film épisode 1 HD.mp4", friendlyFileName("Mon film: épisode 1 / HD", "mp4"))
        assertEquals("Fête party.mp4", friendlyFileName("Fête 🎉 party", "mp4"))
        assertEquals("a b.txt", friendlyFileName("a?*\"<>|b", "txt"))
    }

    @Test
    fun lesCheminsEtLesFichiersCachesNePassentPas() {
        assertEquals("etc passwd.txt", friendlyFileName("../../etc/passwd", "txt"))
        assertEquals("hidden.pdf", friendlyFileName("...hidden", "pdf"))
        val name = friendlyFileName("C:\\Windows\\system32", "dll")
        assertFalse(name.contains('\\') || name.contains(':') || name.contains('/'))
    }

    @Test
    fun uneExtensionDejaPresenteNEstPasRepetee() {
        assertEquals("movie.mp4", friendlyFileName("movie.mp4", "mp4"))
        assertEquals("Clip.mp4", friendlyFileName("Clip.MP4", ".mp4"))
    }

    @Test
    fun unTitreVideDonneLeNomParDefaut() {
        assertEquals("novastream.mp3", friendlyFileName("", "mp3"))
        assertEquals("novastream", friendlyFileName("???", ""))
        assertEquals("fichier.zip", friendlyFileName("", "zip", fallback = "fichier"))
    }

    @Test
    fun leNomEstLimiteEnGardantLExtension() {
        val name = friendlyFileName("a".repeat(300), "mp4")
        assertEquals(100, name.length)
        assertTrue(name.endsWith(".mp4"))
        val noExtension = friendlyFileName("b".repeat(300))
        assertEquals(100, noExtension.length)
    }

    @Test
    fun uneCoupureNeCasseJamaisUnEmoji() {
        val name = friendlyFileName("é".repeat(95) + "😀😀😀", "mp4")
        assertTrue(name.length <= 100)
        assertFalse(name.any { Character.isHighSurrogate(it) })
    }

    @Test
    fun leTitreProposeSuitLOrdreTitrePagePuisAdresse() {
        val url = "https://a.com/files/Mon_Film-2024.mp4?x=1"
        assertEquals("Titre", proposedTitle("Titre", "Page", url))
        assertEquals("Page du site", proposedTitle("  ", "Page  du   site", url))
        assertEquals("Mon Film 2024", proposedTitle("", "", url))
        assertEquals("", proposedTitle("", "", "https://a.com/"))
    }

    @Test
    fun leTitreProposeEstLimite() {
        assertEquals(120, proposedTitle("x".repeat(500), "", "https://a.com/a.mp4").length)
    }

    @Test
    fun leNomAnnonceParLeServeurEstLu() {
        assertEquals("a b.mp4", dispositionFileName("attachment; filename=\"a b.mp4\""))
        assertEquals("film.mkv", dispositionFileName("attachment; filename=film.mkv; size=12"))
        assertEquals("été.pdf", dispositionFileName("attachment; filename*=UTF-8''%C3%A9t%C3%A9.pdf"))
        assertEquals("c.txt", dispositionFileName("attachment; filename=\"../../c.txt\""))
        assertEquals(null, dispositionFileName("inline"))
        assertEquals(null, dispositionFileName(null))
        assertEquals(null, dispositionFileName("  "))
    }

    @Test
    fun lExtensionChoisieSuitLOrdreServeurAdresseType() {
        assertEquals("mkv", chooseExtension("https://a.com/x.mp4", "attachment; filename=film.mkv", "video/mp4"))
        assertEquals("mp4", chooseExtension("https://a.com/x.mp4?id=1", null, "video/webm"))
        assertEquals("mp4", chooseExtension("https://a.com/download.php?id=3", null, "video/mp4"))
        assertEquals("mp3", chooseExtension("https://a.com/get", null, "audio/mpeg"))
        assertEquals("", chooseExtension("https://a.com/get", null, "application/octet-stream"))
    }

    @Test
    fun laQualiteSAjouteAuNomSeulementQuandOnLeDemande() {
        assertEquals("Film (720P HD).mp4", downloadFileName("Film", "720P HD", "mp4", withQuality = true))
        assertEquals("Film.mp4", downloadFileName("Film", "720P HD", "mp4", withQuality = false))
        assertEquals("Film.mp4", downloadFileName("Film", "", "mp4", withQuality = true))
    }
}
