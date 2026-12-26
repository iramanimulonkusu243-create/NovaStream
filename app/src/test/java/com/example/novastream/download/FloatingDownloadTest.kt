package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatingDownloadTest {
    private val page = "https://exemple.org/rapport"

    @Test
    fun leBoutonFlottantParaitQuandLaPageAUnFichierEtAucunBoutonVisible() {
        assertTrue(showsFloatingDownload(page, files = 1, pageButtons = 0, hasError = false))
        assertTrue(showsFloatingDownload(page, files = 7, pageButtons = 0, hasError = false))
    }

    @Test
    fun uneFoisUnBoutonDeLaPageAffichePersonneNeLeDouble() {
        assertFalse(showsFloatingDownload(page, files = 1, pageButtons = 1, hasError = false))
        assertFalse(showsFloatingDownload(page, files = 3, pageButtons = 5, hasError = false))
    }

    @Test
    fun sansFichierPasDeBouton() {
        assertFalse(showsFloatingDownload(page, files = 0, pageButtons = 0, hasError = false))
        assertFalse(showsFloatingDownload(page, files = -2, pageButtons = 0, hasError = false))
    }

    @Test
    fun jamaisSurUnePageEnErreur() {
        assertFalse(showsFloatingDownload(page, files = 1, pageButtons = 0, hasError = true))
    }

    @Test
    fun jamaisSurYouTube() {
        for (url in listOf(
            "https://www.youtube.com/watch?v=abc",
            "https://m.youtube.com/",
            "https://youtu.be/abc",
            "https://music.youtube.com/",
            "https://www.youtube-nocookie.com/embed/abc"
        )) {
            assertFalse(url, showsFloatingDownload(url, files = 2, pageButtons = 0, hasError = false))
        }
    }

    @Test
    fun jamaisSansAdresseValideEnHttp() {
        assertFalse(showsFloatingDownload(null, files = 1, pageButtons = 0, hasError = false))
        assertFalse(showsFloatingDownload("", files = 1, pageButtons = 0, hasError = false))
        assertFalse(showsFloatingDownload("about:blank", files = 1, pageButtons = 0, hasError = false))
        assertFalse(showsFloatingDownload("file:///sdcard/a.html", files = 1, pageButtons = 0, hasError = false))
    }

    @Test
    fun uneAdresseAvecDesCaracteresRaresResteAcceptee() {
        // Régression : l'ancienne lecture stricte de l'adresse refusait ces pages, donc aucun bouton n'y paraissait.
        assertTrue(showsFloatingDownload("https://exemple.org/a|b?x={1}", files = 1, pageButtons = 0, hasError = false))
    }

    @Test
    fun lePauseAvantAffichageEstCourteMaisReelle() {
        assertEquals(500L, FLOATING_DOWNLOAD_DELAY_MS)
    }
}
