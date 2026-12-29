package com.example.novastream.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebCompatTest {

    // ----- Cadres intégrés (iframes) -----

    @Test
    fun cadresAutorises() {
        listOf(
            "https://www.facebook.com/plugins/like.php?x=1",
            "HTTPS://EXAMPLE.COM/",
            "about:blank",
            "about:blank#blocked",
            "about:srcdoc",
            "blob:https://www.pinterest.com/6b1f-22",
            "data:text/html;charset=utf-8,<p>bonjour</p>",
            "javascript:void(0)"
        ).forEach { assertTrue("devrait être autorisé : $it", allowsSubFrameLoad(it)) }
    }

    @Test
    fun cadresRefuses() {
        listOf(
            "http://example.com/",
            "intent://scan/#Intent;scheme=zxing;end",
            "market://details?id=com.example",
            "file:///data/data/com.novastream.app/secret",
            "content://com.android.providers/x",
            "ftp://example.com/",
            "mailto:a@b.c",
            "tel:+25712345678",
            "fb://profile/42",
            "about:config",
            "about:",
            ""
        ).forEach { assertFalse("devrait être refusé : $it", allowsSubFrameLoad(it)) }
    }

    // ----- Connexion Google -----

    @Test
    fun pagesDeConnexionGoogleReconnues() {
        listOf(
            "https://accounts.google.com/o/oauth2/v2/auth?client_id=abc&redirect_uri=https%3A%2F%2Fsite.example%2Fcb&response_type=code",
            "https://accounts.google.com/o/oauth2/auth?scope=a|b",
            "https://accounts.google.com/signin/v2/identifier?flowName=GlifWebSignIn",
            "https://accounts.google.com/v3/signin/identifier?continue=https://x.y/",
            "https://accounts.google.com/ServiceLogin?service=youtube",
            "https://ACCOUNTS.GOOGLE.COM/AccountChooser?x=1",
            "https://accounts.google.com./signin/v2/identifier"
        ).forEach { assertTrue("devrait être une connexion Google : $it", isGoogleSignInUrl(it)) }
    }

    @Test
    fun autresAdressesGoogleNeSontPasVisees() {
        listOf(
            "https://accounts.google.com/gsi/button?client_id=abc",
            "https://accounts.google.com/gsi/iframe/select?client_id=abc",
            "https://accounts.google.com/Logout",
            "https://www.google.com/",
            "https://myaccount.google.com/",
            "https://accounts.google.com.evil.example/o/oauth2/auth",
            "https://accounts.google.com@evil.example/o/oauth2/auth",
            "http://accounts.google.com/o/oauth2/auth",
            "about:blank",
            "",
            null
        ).forEach { assertFalse("ne devrait pas être une connexion Google : $it", isGoogleSignInUrl(it)) }
    }

    @Test
    fun hoteHttps() {
        assertEquals("accounts.snapchat.com", httpsHost("https://Accounts.Snapchat.com/v2/login?a=b"))
        assertEquals("example.com", httpsHost("https://user:pw@example.com:8443/x"))
        assertEquals("evil.example", httpsHost("https://accounts.google.com@evil.example/"))
        assertNull(httpsHost("http://example.com"))
        assertNull(httpsHost("https://"))
        assertNull(httpsHost(null))
    }

    // ----- Erreurs HTTP -----

    @Test
    fun erreursHttpClassees() {
        assertEquals(HttpIssue.BAD_REQUEST, classifyHttpStatus(400))
        assertEquals(HttpIssue.BAD_REQUEST, classifyHttpStatus(431))
        assertEquals(HttpIssue.DENIED, classifyHttpStatus(401))
        assertEquals(HttpIssue.DENIED, classifyHttpStatus(403))
        assertEquals(HttpIssue.TOO_MANY_REQUESTS, classifyHttpStatus(429))
        assertEquals(HttpIssue.SERVER, classifyHttpStatus(500))
        assertEquals(HttpIssue.SERVER, classifyHttpStatus(503))
        assertEquals(HttpIssue.OTHER, classifyHttpStatus(418))
    }

    @Test
    fun pagesIntrouvablesEtReussitesNeDisentRien() {
        listOf(100, 200, 204, 301, 302, 304, 399, 404, 410, 600, 0, -1).forEach {
            assertNull("aucun avis attendu pour $it", classifyHttpStatus(it))
        }
    }

    // ----- Moteur Web -----

    @Test
    fun versionDuMoteurWeb() {
        assertEquals(120, webViewMajorVersion("120.0.6099.230"))
        assertEquals(98, webViewMajorVersion(" 98.0.4758.101 "))
        assertEquals(7, webViewMajorVersion("7"))
        assertNull(webViewMajorVersion(""))
        assertNull(webViewMajorVersion(null))
        assertNull(webViewMajorVersion("abc"))
        assertNull(webViewMajorVersion("v120.0"))
    }

    @Test
    fun moteurWebAncien() {
        assertFalse(isOutdatedWebView(null))
        assertFalse(isOutdatedWebView(0))
        assertTrue(isOutdatedWebView(1))
        assertTrue(isOutdatedWebView(RECENT_WEBVIEW_MAJOR - 1))
        assertFalse(isOutdatedWebView(RECENT_WEBVIEW_MAJOR))
        assertFalse(isOutdatedWebView(144))
    }

    @Test
    fun nomsDePaquetAndroid() {
        assertTrue(isAndroidPackageName("com.google.android.webview"))
        assertTrue(isAndroidPackageName("com.android.chrome"))
        assertTrue(isAndroidPackageName("com.example.app_2"))
        assertFalse(isAndroidPackageName(""))
        assertFalse(isAndroidPackageName("webview"))
        assertFalse(isAndroidPackageName("com..webview"))
        assertFalse(isAndroidPackageName("1com.google"))
        assertFalse(isAndroidPackageName("com.google.android.webview&hl=fr"))
        assertFalse(isAndroidPackageName("com.google/../x"))
    }

    // ----- Effacer les données d'un site -----

    @Test
    fun nomsDesCookies() {
        assertEquals(listOf("a", "b"), cookieNames("a=1; b=2; a=3"))
        assertEquals(listOf("flag", "x"), cookieNames("flag; x=1"))
        assertEquals(listOf("token"), cookieNames("token=a=b=c"))
        assertEquals(emptyList<String>(), cookieNames(null))
        assertEquals(emptyList<String>(), cookieNames(""))
        assertEquals(emptyList<String>(), cookieNames(" ; ;"))
    }

    @Test
    fun domainesDesCookies() {
        assertEquals(
            listOf("accounts.snapchat.com", ".accounts.snapchat.com", "snapchat.com", ".snapchat.com"),
            cookieDomainsFor("Accounts.Snapchat.com")
        )
        assertEquals(listOf("snapchat.com", ".snapchat.com"), cookieDomainsFor("snapchat.com."))
        val composed = cookieDomainsFor("www.exemple.co.uk")
        assertTrue(composed.containsAll(listOf("www.exemple.co.uk", "exemple.co.uk", ".exemple.co.uk")))
        assertFalse("jamais un domaine d'une seule étiquette", composed.contains("uk") || composed.contains(".uk"))
        assertEquals(listOf("localhost"), cookieDomainsFor("localhost"))
        assertEquals(listOf("192.168.1.1"), cookieDomainsFor("192.168.1.1"))
        assertEquals(emptyList<String>(), cookieDomainsFor(""))
        assertEquals(emptyList<String>(), cookieDomainsFor("a..b"))
        assertEquals(emptyList<String>(), cookieDomainsFor("a b.com"))
    }

    @Test
    fun cookieExpire() {
        assertEquals(
            "sid=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/; Domain=.snapchat.com",
            expiredCookie("sid", ".snapchat.com")
        )
        assertEquals("sid=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/", expiredCookie("sid", null))
        assertEquals("sid=; Max-Age=0; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Path=/v2", expiredCookie("sid", "", "/v2"))
    }
}
