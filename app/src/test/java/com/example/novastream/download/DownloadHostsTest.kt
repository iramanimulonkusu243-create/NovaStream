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
}
