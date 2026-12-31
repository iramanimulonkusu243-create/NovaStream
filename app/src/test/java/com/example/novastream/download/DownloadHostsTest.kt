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
    fun lesTelechargementsSontProposesHorsYouTubeGoogleEtPagesInterdites() {
        assertTrue(canOfferDownloads("https://example.com/page"))
        assertTrue(canOfferDownloads("http://example.com/page"))
        assertFalse(canOfferDownloads("https://www.youtube.com/watch?v=abc"))
        assertFalse(canOfferDownloads("https://music.youtube.com/"))
        listOf(
            "https://www.google.com/search?q=video",
            "https://images.google.com/",
            "https://lens.google.com/",
            "https://accounts.google.com/signin/",
            "https://drive.google.com/",
            "https://www.google.cd/",
            "https://www.google.co.uk/",
            "https://photos.google.com/",
            "https://www.googleusercontent.com/"
        ).forEach { assertFalse(it, canOfferDownloads(it)) }
        listOf("https://notgoogle.com/", "https://google.com.evil.example/", "https://example.com/google.com/")
            .forEach { assertTrue(it, canOfferDownloads(it)) }
        assertFalse(canOfferDownloads("about:blank"))
        assertFalse(canOfferDownloads(null))
    }

    @Test
    fun facebookEtSesSousDomainesSontReconnuMaisPasLesDomainesQuiLImitent() {
        listOf("facebook.com", "www.facebook.com", "m.facebook.com", "web.facebook.com", "fb.watch", "www.fb.watch", "fb.com", "m.fb.com", "fbcdn.net", "z-m-static.xx.fbcdn.net", "fbsbx.com", "lookaside.fbsbx.com", "messenger.com", "www.messenger.com", "m.me")
            .forEach { assertTrue(it, isFacebookHost(it)) }
        listOf("notfacebook.com", "facebook.com.evil.org", "evilfacebook.com", "example.com", "")
            .forEach { assertFalse(it, isFacebookHost(it)) }
        assertFalse(isFacebookHost(null))
    }

    @Test
    fun leTelechargementEstDesactiveUniquementSurFacebookEtYoutube() {
        listOf(
            "https://facebook.com/watch/",
            "https://www.facebook.com/video.php",
            "https://m.facebook.com/reel/123",
            "https://fb.watch/abc",
            "https://z-m-static.xx.fbcdn.net/rsrc.php",
            "https://lookaside.fbsbx.com/file",
            "https://www.messenger.com/"
        ).forEach { assertFalse(it, canOfferDownloads(it)) }
        assertTrue(canOfferDownloads("https://instagram.com/reel/123"))
        assertTrue(canOfferDownloads("https://example.com/video.mp4"))
        assertFalse(canOfferDownloads("https://youtube.com/watch?v=abc"))
    }

    @Test
    fun lesPagesDeConnexionEtDInscriptionSontReconnuesSurTousLesSites() {
        listOf(
            "https://m.facebook.com/login/",
            "https://accounts.google.com/signin/v2/identifier",
            "https://example.com/sign-in",
            "https://example.com/signup",
            "https://example.com/register",
            "https://example.com/inscription",
            "https://example.com/connexion",
            "https://example.com/account/password-reset"
        ).forEach { assertTrue(it, isAuthenticationPage(it)); assertFalse(it, canOfferDownloads(it)) }

        listOf(
            "https://example.com/videos",
            "https://example.com/description/film",
            "https://example.com/downloads/video.mp4",
            "https://example.com/profile"
        ).forEach { assertFalse(it, isAuthenticationPage(it)); assertTrue(it, canOfferDownloads(it)) }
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
}
