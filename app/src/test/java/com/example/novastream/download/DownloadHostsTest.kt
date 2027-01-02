package com.example.novastream.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadHostsTest {
    @Test
    fun lesSitesDeYouTubeEtLeursSousDomainesSontReconnus() {
        listOf(
            "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be",
            "youtube-nocookie.com", "r4---sn-abc.googlevideo.com", "i.ytimg.com", "yt3.ggpht.com", "YOUTUBE.COM."
        ).forEach { assertTrue(it, isYouTubeHost(it)) }
    }

    @Test
    fun lesNomsQuiRessemblentSeulementNeSontPasYouTube() {
        listOf("notyoutube.com", "youtube.com.evil.com", "evilyoutu.be", "example.com", "", "  ").forEach {
            assertFalse(it, isYouTubeHost(it))
        }
        assertFalse(isYouTubeHost(null))
    }

    @Test
    fun lHoteEstLuEnMinusculesPourLesAdressesWebSeulement() {
        assertEquals("example.com", hostOfWebUrl("https://Example.COM/a?b#c"))
        assertEquals("example.com", hostOfWebUrl("http://example.com:8080/x"))
        assertNull(hostOfWebUrl("ftp://example.com/x"))
        assertNull(hostOfWebUrl("javascript:alert(1)"))
        assertNull(hostOfWebUrl("blob:https://example.com/0a1b"))
        assertNull(hostOfWebUrl("not a url"))
        assertNull(hostOfWebUrl("   "))
        assertNull(hostOfWebUrl(null))
    }

    @Test
    fun uneAdresseAvecDesCaracteresQueJavaRefuseDonneQuandMemeSonHote() {
        // java.net.URI refusait toutes ces adresses : le bouton de téléchargement n'apparaissait alors pas sur la page.
        listOf(
            "https://exemple.org/a|b",
            "https://exemple.org/a?x=1|2",
            "https://exemple.org/a?ids[]=1&ids[]=2",
            "https://exemple.org/{id}/fichier",
            "https://exemple.org/a^b",
            "https://exemple.org/a`b",
            "https://exemple.org/100%/page",
            "https://exemple.org/a b",
            "https://exemple.org/p?q=caf\u00e9"
        ).forEach {
            assertEquals(it, "exemple.org", hostOfWebUrl(it))
            assertTrue(it, canOfferDownloads(it))
        }
        assertEquals("a.com", hostOfWebUrl("HTTPS://A.com#frag"))
        assertEquals("a.com", hostOfWebUrl("https://a.com?x=1"))
        assertEquals("a.com", hostOfWebUrl("https://a.com./x"))
        assertEquals("[::1]", hostOfWebUrl("http://[::1]:8080/x"))
        assertEquals("exemple_site.org", hostOfWebUrl("https://exemple_site.org/x"))
    }

    @Test
    fun uneAdresseSansVraiHoteNEstPasLue() {
        listOf(
            "https:///fichier", "https://", "https://@/x", "https://:8080/x", "https://exa mple.com/x",
            "https://exa<mple.com/", "https://ex%61mple.com/", "https://[::1/x", "http:/exemple.org", "://exemple.org"
        ).forEach { assertNull(it, hostOfWebUrl(it)) }
    }

    @Test
    fun lAntiSlashEstLuCommeUneBarreOblique() {
        // Les navigateurs lisent « \ » comme « / » : « youtube.com\@evil.com » mène à youtube.com, pas à evil.com.
        assertEquals("youtube.com", hostOfWebUrl("https://youtube.com\\@evil.com/"))
        assertFalse(canOfferDownloads("https://youtube.com\\@evil.com/"))
        assertEquals("evil.com", hostOfWebUrl("https://evil.com\\youtube.com/"))
    }

    @Test
    fun unNomDeYouTubeAvantUnArobaseNEstPasLHote() {
        assertEquals("evil.com", hostOfWebUrl("https://youtube.com@evil.com/"))
        assertTrue(canOfferDownloads("https://m.youtube.com@evil.com/"))
    }

    @Test
    fun lesTelechargementsSontProposesPartoutSaufSurYouTube() {
        assertTrue(canOfferDownloads("https://example.com/page"))
        assertTrue(canOfferDownloads("http://example.com/page"))
        assertFalse(canOfferDownloads("https://www.youtube.com/watch?v=abc"))
        assertFalse(canOfferDownloads("https://music.youtube.com/"))
        assertFalse(canOfferDownloads("about:blank"))
        assertFalse(canOfferDownloads(null))
    }

    @Test
    fun httpDevientHttpsEtLeResteEstRefuse() {
        assertEquals("https://a.com/x", toHttpsUrl("http://a.com/x"))
        assertEquals("https://a.com/x", toHttpsUrl("https://a.com/x"))
        assertEquals("https://a.com/x", toHttpsUrl("  https://a.com/x  "))
        assertNull(toHttpsUrl("ftp://a.com/x"))
        assertNull(toHttpsUrl("blob:https://a.com/x"))
        assertNull(toHttpsUrl(""))
    }

    @Test
    fun lesCookiesNeVontQuAuMemeSite() {
        assertTrue(isSameSite("https://exemple.org/page", "https://exemple.org/f.pdf"))
        assertTrue(isSameSite("https://www.exemple.org/page", "https://exemple.org/f.pdf"))
        assertTrue(isSameSite("https://exemple.org/page", "https://cdn.exemple.org/f.pdf"))
        assertFalse(isSameSite("https://exemple.org/page", "https://autre.com/f.pdf"))
        assertFalse(isSameSite("https://exemple.org/page", "https://evilexemple.org/f.pdf"))
        assertFalse(isSameSite("https://exemple.org/page", "ftp://exemple.org/f.pdf"))
        assertFalse(isSameSite(null, "https://exemple.org/f.pdf"))
    }

    @Test
    fun lesCookiesFacebookNeVontQuAuxDomainesMediaOfficiels() {
        val facebookPage = "https://m.facebook.com/watch"
        assertEquals(
            facebookPage,
            downloadCookieUrl(facebookPage, "https://scontent.xx.fbcdn.net/video.mp4")
        )
        assertEquals(
            "https://www.facebook.com/watch",
            downloadCookieUrl("https://www.facebook.com/watch", "https://video.fbsbx.com/clip.mp4")
        )
        assertNull(downloadCookieUrl(facebookPage, "https://fbcdn.net.attacker.example/video.mp4"))
        assertNull(downloadCookieUrl(facebookPage, "https://cdn.example/video.mp4"))
        assertNull(downloadCookieUrl("https://example.com/watch", "https://scontent.xx.fbcdn.net/video.mp4"))
    }

    @Test
    fun lesCookiesDeSessionFacebookSontAjoutesSeulementPourLeurCdn() {
        val cookies = "c_user=123; xs=secret"
        val facebookPage = "https://m.facebook.com/watch"
        assertEquals(
            cookies,
            downloadHeaders(facebookPage, "https://scontent.xx.fbcdn.net/video.mp4", "", cookies)["Cookie"]
        )
        assertFalse(
            downloadHeaders(facebookPage, "https://cdn.example/video.mp4", "", cookies).containsKey("Cookie")
        )
    }
}
