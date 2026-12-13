package com.example.novastream.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebAddressTest {

    @Test
    fun adressesReconnues() {
        listOf(
            "youtube.com",
            "https://example.com/a?b=c",
            "http://example.com",
            "mon-site.cd",
            "sub.domain.co.uk/path",
            "HTTPS://EXAMPLE.COM"
        ).forEach { assertTrue("devrait être une adresse : $it", isWebAddressInput(it)) }
    }

    @Test
    fun rechercheEtSchemasDangereuxRefuses() {
        listOf(
            "football",
            "football match",
            "javascript://example.com/%0Aalert(1)",
            "ftp://example.com",
            "a.b",
            "192.168.1.1",
            "",
            "   ",
            "exemple..com",
            "example.c0m",
            "intent://scan/#Intent;scheme=zxing;end"
        ).forEach { assertFalse("ne devrait pas être une adresse : $it", isWebAddressInput(it)) }
    }

    @Test
    fun domaineSansSchemaDevientHttps() {
        assertEquals("https://youtube.com", resolveWebAddress("youtube.com"))
    }

    @Test
    fun urlCompleteResteInchangee() {
        assertEquals("http://example.com/x", resolveWebAddress("http://example.com/x"))
    }

    @Test
    fun rechercheDevientUneRechercheGoogleEncodee() {
        assertEquals("https://www.google.com/search?q=football+match", resolveWebAddress("football match"))
        assertEquals("https://www.google.com/search?q=caf%C3%A9", resolveWebAddress("café"))
    }

    @Test
    fun saisieVideOuvreGoogle() {
        assertEquals("https://www.google.com/", resolveWebAddress(""))
    }

    @Test
    fun schemaJavascriptNEstJamaisOuvert() {
        assertTrue(resolveWebAddress("javascript://example.com/%0Aalert(1)").startsWith("https://www.google.com/search?q="))
    }

    @Test
    fun lienDirectDoitEtreHttps() {
        assertTrue(isHttpsUrl("https://example.com/video.mp4"))
        assertFalse(isHttpsUrl("http://example.com"))
        assertFalse(isHttpsUrl("example.com"))
        assertFalse(isHttpsUrl("https://"))
        assertFalse(isHttpsUrl("https://exa mple.com"))
        assertFalse(isHttpsUrl("javascript:alert(1)"))
    }
}
