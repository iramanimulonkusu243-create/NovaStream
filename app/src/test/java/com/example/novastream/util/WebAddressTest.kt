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

    @Test
    fun detectionDesDomainesFacebookEstLimiteeAuxDomainesOfficiels() {
        listOf(
            "https://facebook.com/",
            "https://www.facebook.com/",
            "https://m.facebook.com/login",
            "https://web.facebook.com/",
            "https://fb.com/"
        ).forEach { assertTrue("devrait être Facebook : $it", isFacebookHost(it)) }

        listOf(
            "https://notfacebook.com/",
            "https://facebook.com.example.org/",
            "https://example.com/?next=https://facebook.com",
            "javascript://facebook.com/"
        ).forEach { assertFalse("ne devrait pas être Facebook : $it", isFacebookHost(it)) }
        assertFalse(isFacebookHost(null))
    }

    @Test
    fun fenetreSecondaireExigeHttpsEtGesteUtilisateur() {
        assertTrue(canOpenSecurePopup("https://www.facebook.com/", true))
        assertTrue(canOpenSecurePopup("https://accounts.example.com/oauth", true))
        assertFalse(canOpenSecurePopup("https://accounts.example.com/oauth", false))
        assertFalse(canOpenSecurePopup("http://example.com/", true))
        assertFalse(canOpenSecurePopup("javascript:alert(1)", true))
        assertFalse(canOpenSecurePopup("about:blank", true))
        assertFalse(canOpenSecurePopup(null, true))
    }

    @Test
    fun navigationHttpsEtPageVierge() {
        assertEquals(NavigationDecision.Load, decideNavigation("https://www.google.com/"))
        assertEquals(NavigationDecision.Load, decideNavigation("HTTPS://EXAMPLE.COM/a?b=c"))
        assertEquals(NavigationDecision.Load, decideNavigation("about:blank"))
    }

    @Test
    fun navigationHttpEstPasseeEnHttps() {
        assertEquals(NavigationDecision.Upgrade("https://example.com/a?b=c"), decideNavigation("http://example.com/a?b=c"))
        assertEquals(NavigationDecision.Upgrade("https://example.com"), decideNavigation("HTTP://example.com"))
    }

    @Test
    fun navigationMailTelSmsSontConfiesAuTelephone() {
        assertEquals(NavigationDecision.External("mailto:a@b.cd"), decideNavigation("mailto:a@b.cd"))
        assertEquals(NavigationDecision.External("tel:+243900000000"), decideNavigation("TEL:+243900000000"))
        assertEquals(NavigationDecision.External("sms:+243900000000"), decideNavigation("sms:+243900000000"))
    }

    @Test
    fun navigationAutresSchemasSontBloques() {
        listOf(
            "intent://scan/#Intent;scheme=zxing;end",
            "market://details?id=com.example",
            "javascript:alert(1)",
            "file:///data/data/com.novastream.app/databases/x",
            "content://media/external/images",
            "data:text/html,<script>alert(1)</script>",
            "fb://profile/123",
            "vnd.youtube://watch?v=dQw4w9WgXcQ",
            "ftp://example.com/x",
            "example.com",
            "",
            "   "
        ).forEach { assertEquals("devrait être bloqué : $it", NavigationDecision.Block, decideNavigation(it)) }
    }

    @Test
    fun adresseAffichee() {
        assertEquals("www.google.com", displayUrl("https://www.google.com/"))
        assertEquals("example.com/a?b=c", displayUrl("http://example.com/a?b=c"))
        assertEquals("example.com/page", displayUrl("  HTTPS://example.com/page/  "))
        assertEquals("about:blank", displayUrl("about:blank"))
        assertEquals("", displayUrl("   "))
    }
}
